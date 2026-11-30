import { useEffect, useMemo, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { Building2, CreditCard, Loader2, Lock, ShieldCheck, X } from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";

function formatCardNumber(value) {
  return value.replace(/\W/gi, "").replace(/(.{4})/g, "$1 ").trim();
}

function formatExpiry(value) {
  const digits = value.replace(/\W/gi, "").slice(0, 4);
  if (digits.length >= 3) {
    return `${digits.slice(0, 2)}/${digits.slice(2)}`;
  }
  return digits;
}

function formatMoney(value) {
  if (value === null || value === undefined || value === "") return "-";
  return `₹${Number(value).toLocaleString("en-IN")}`;
}

function formatDays(days) {
  if (!days) return "-";
  if (days <= 30) return `${days} days`;
  const months = Math.floor(days / 30);
  const remaining = days % 30;
  return remaining > 0 ? `${months} month${months > 1 ? "s" : ""} ${remaining} days` : `${months} month${months > 1 ? "s" : ""}`;
}

export default function ClientPayment() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const requestId = searchParams.get("requestId");

  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [request, setRequest] = useState(null);
  const [center, setCenter] = useState(null);
  const [user, setUser] = useState(null);
  const [agreed, setAgreed] = useState(false);

  const [cardData, setCardData] = useState({
    name: "",
    number: "",
    expiry: "",
    cvv: "",
  });
  const [cardErrors, setCardErrors] = useState({});

  useEffect(() => {
    const token = localStorage.getItem("token");
    if (!token) {
      navigate("/login");
      return;
    }

    if (!requestId) {
      setError("Missing request ID");
      return;
    }

    loadData();
  }, [navigate, requestId]);

  const loadData = async () => {
    try {
      setLoading(true);
      setError("");
      const [reqRes, centerRes, userRes] = await Promise.all([
        api.get(`/api/requests/me`),
        api.get(`/api/centers/${searchParams.get("centerId") || ""}`),
        api.get(`/api/users/me`),
      ]);

      const reqs = reqRes.data || [];
      const req = reqs.find((r) => r.id === requestId);
      if (!req) {
        setError("Request not found");
        setLoading(false);
        return;
      }
      setRequest(req);
      setCenter(centerRes.data || null);
      setUser(userRes.data || null);
    } catch (fetchError) {
      const responseData = fetchError.response?.data;
      const msg = typeof responseData === "string" ? responseData : (responseData?.error || "Unable to load payment details");
      setError(msg);
    } finally {
      setLoading(false);
    }
  };

  const priceBreakdown = useMemo(() => {
    if (!request || !center || typeof center !== "object") return null;
    const monthlyPrice = center.monthlyPrice;
    const yearlyPrice = center.yearlyPrice;
    const duration = request.duration || "Monthly";

    let perSeat = null;
    let label = "";

    if (duration === "Yearly") {
      perSeat = yearlyPrice;
      label = "Yearly Price";
      if (perSeat == null && monthlyPrice != null) {
        perSeat = monthlyPrice * 12;
        label = "Monthly Price × 12 (Yearly)";
      }
    } else if (duration === "Quarterly") {
      perSeat = monthlyPrice != null ? monthlyPrice * 3 : null;
      label = "Monthly Price × 3 (Quarterly)";
    } else if (duration === "HalfYearly") {
      perSeat = monthlyPrice != null ? monthlyPrice * 6 : null;
      label = "Monthly Price × 6 (Half-Yearly)";
    } else {
      perSeat = monthlyPrice;
      label = "Monthly Price";
    }

    if (perSeat == null) {
      perSeat = 5000;
      label = "Default Price";
    }

    return {
      amount: Number(perSeat.toFixed(2)),
      label,
      duration,
      seats: request.seatsRequired || "-",
    };
  }, [request, center]);

  const price = priceBreakdown ? priceBreakdown.amount : null;

  const durationLabel = useMemo(() => {
    return request?.duration || "Monthly";
  }, [request]);

  const handleCardInputChange = (field) => (e) => {
    let value = e.target.value;
    if (field === "number") value = formatCardNumber(value).slice(0, 23);
    if (field === "expiry") value = formatExpiry(value);
    if (field === "cvv") value = value.replace(/\D/g, "").slice(0, 4);
    setCardData((data) => ({ ...data, [field]: value }));
    setCardErrors((errs) => ({ ...errs, [field]: undefined }));
  };

  const validateCard = () => {
    const errors = {};
    const cleanNumber = cardData.number.replace(/\s/g, "");

    if (!cardData.name.trim()) errors.name = "Cardholder name is required";
    if (cleanNumber.length !== 16 || !/^\d+$/.test(cleanNumber)) {
      errors.number = "Valid 16-digit card number is required";
    }
    if (cardData.expiry.length !== 5 || !/^\d{2}\/\d{2}$/.test(cardData.expiry)) {
      errors.expiry = "Valid expiry (MM/YY) is required";
    }
    if (cardData.cvv.length < 3) {
      errors.cvv = "Valid CVV is required";
    }
    if (!agreed) errors.agreed = "You must accept the terms before proceeding";

    return errors;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setSuccess("");

    const validationErrors = validateCard();
    if (Object.keys(validationErrors).length > 0) {
      setCardErrors(validationErrors);
      return;
    }

    try {
      setSubmitting(true);

      // 1. Reserve the dates. Other clients are blocked for a few minutes; repeating this call is safe.
      const bookingRes = await api.post(`/api/bookings/from-request/${requestId}`);
      const booking = bookingRes.data;

      // 2. Create the payment order for that reservation.
      const orderRes = await api.post(`/api/payments/booking/${booking.id}/initiate`);

      // 3. Pay at the (dummy) gateway with a TEST card. It answers with a payment id and a signature.
      const payRes = await api.post(`/api/payments/${orderRes.data.id}/pay`, {
        cardHolder: cardData.name.trim(),
        cardNumber: cardData.number.replace(/\s/g, ""),
        expiry: cardData.expiry,
        cvv: cardData.cvv,
      });

      // 4. Our server verifies the signature, re-checks the dates and only then confirms the booking.
      await api.post(`/api/payments/${orderRes.data.id}/verify`, {
        gatewayPaymentId: payRes.data.gatewayPaymentId,
        signature: payRes.data.signature,
        acceptedTerms: agreed,
      });

      setSuccess("Payment verified! Your seat is confirmed. Opening your agreement...");
      setTimeout(() => {
        navigate(`/client/terms?bookingId=${booking.id}`);
      }, 1200);
    } catch (submitError) {
      const responseData = submitError.response?.data;
      const msg = typeof responseData === "string" ? responseData : "Payment failed. Please try again.";
      if (msg.toLowerCase().includes("no longer available")) {
        setError("This center is no longer available for the selected dates. Please choose other dates or another center.");
      } else {
        setError(msg);
      }
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <DashboardLayout role="client" user={user}>
        <PageHeader theme="client" eyebrow="Client Portal" title="Payment" description="Complete your booking payment." />
        <section className="flex items-center justify-center py-20">
          <Loader2 className="h-8 w-8 animate-spin text-emerald-600" />
        </section>
      </DashboardLayout>
    );
  }

  return (
    <DashboardLayout role="client" user={user}>
      <PageHeader
        theme="client"
        eyebrow="Client Portal"
        title="Payment & Confirm Seat"
        description="Pay with a test card to confirm your booking and receive your agreement."
        actions={
          request ? (
            <button onClick={() => navigate(-1)} className="btn-secondary px-4 py-2">
              <X className="h-4 w-4" /> Back
            </button>
          ) : null
        }
      />

      {error ? <div className="alert-error mb-6">{error}</div> : null}
      {success ? (
        <div className="alert-success mb-6">{success}</div>
      ) : null}

      {request && (
        <section className="grid gap-6 xl:grid-cols-2">
          <div className="card p-6 space-y-5">
            <div className="flex items-center gap-3">
              <div className="h-10 w-10 rounded-2xl bg-brand-50 flex items-center justify-center">
                <Building2 className="h-5 w-5 text-brand-600" />
              </div>
              <div>
                <p className="text-xs text-slate-500 uppercase tracking-wide">Center</p>
                <p className="text-lg font-bold text-slate-900">{center?.name || request.centerName || "Center"}</p>
              </div>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4 space-y-2 text-sm">
              <div className="flex justify-between"><span className="text-slate-500">Duration</span><span className="font-semibold text-slate-900">{durationLabel}</span></div>
              <div className="flex justify-between"><span className="text-slate-500">Seats Required</span><span className="font-semibold text-slate-900">{request.seatsRequired || "-"}</span></div>
              <div className="flex justify-between"><span className="text-slate-500">Preferred Joining</span><span className="font-semibold text-slate-900">{request.preferredJoiningDate ? new Date(request.preferredJoiningDate).toLocaleDateString() : "-"}</span></div>

              {priceBreakdown && (
                <>
                  <div className="flex justify-between border-t border-slate-200 pt-2">
                    <span className="text-slate-500">{priceBreakdown.label}</span>
                    <span className="font-semibold text-slate-900">{formatMoney(priceBreakdown.amount)}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-slate-500">Seats (for reference)</span>
                    <span className="font-semibold text-slate-900">{priceBreakdown.seats}</span>
                  </div>
                  <div className="flex justify-between border-t border-slate-200 pt-2">
                    <span className="text-slate-700">Total Amount</span>
                    <span className="font-bold text-slate-900">{formatMoney(priceBreakdown.amount)}</span>
                  </div>
                </>
              )}
            </div>

            <div className="rounded-2xl border border-amber-200 bg-amber-50 p-4 text-xs text-amber-800">
              This is a <strong>demo payment</strong>. Use test card <strong>4242 4242 4242 4242</strong> (success) or <strong>4000 0000 0000 0002</strong> (declined), any future expiry and any CVV. No real money moves.
            </div>
          </div>

          <form onSubmit={handleSubmit} className="card p-6 space-y-5">
            <div className="flex items-center gap-3">
              <div className="h-10 w-10 rounded-2xl bg-emerald-50 flex items-center justify-center">
                <CreditCard className="h-5 w-5 text-emerald-600" />
              </div>
              <div>
                <p className="text-xs text-slate-500 uppercase tracking-wide">Payment Method</p>
                <p className="text-lg font-bold text-slate-900">Dummy Card</p>
              </div>
            </div>

            <div className="space-y-4">
              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1">Cardholder Name</label>
                <input
                  type="text"
                  value={cardData.name}
                  onChange={handleCardInputChange("name")}
                  placeholder="Name on card"
                  className={`w-full rounded-xl border px-4 py-3 text-sm outline-none transition-all focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 ${cardErrors.name ? "border-rose-500" : "border-slate-300"}`}
                />
                {cardErrors.name && <p className="text-xs text-rose-600 mt-1">{cardErrors.name}</p>}
              </div>

              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1">Card Number</label>
                <input
                  type="text"
                  value={cardData.number}
                  onChange={handleCardInputChange("number")}
                  placeholder="1234 5678 9012 3456"
                  className={`w-full rounded-xl border px-4 py-3 text-sm outline-none transition-all focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 ${cardErrors.number ? "border-rose-500" : "border-slate-300"}`}
                />
                {cardErrors.number && <p className="text-xs text-rose-600 mt-1">{cardErrors.number}</p>}
              </div>

              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className="block text-sm font-medium text-slate-700 mb-1">Expiry</label>
                  <input
                    type="text"
                    value={cardData.expiry}
                    onChange={handleCardInputChange("expiry")}
                    placeholder="MM/YY"
                    className={`w-full rounded-xl border px-4 py-3 text-sm outline-none transition-all focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 ${cardErrors.expiry ? "border-rose-500" : "border-slate-300"}`}
                  />
                  {cardErrors.expiry && <p className="text-xs text-rose-600 mt-1">{cardErrors.expiry}</p>}
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700 mb-1">CVV</label>
                  <input
                    type="password"
                    value={cardData.cvv}
                    onChange={handleCardInputChange("cvv")}
                    placeholder="***"
                    className={`w-full rounded-xl border px-4 py-3 text-sm outline-none transition-all focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 ${cardErrors.cvv ? "border-rose-500" : "border-slate-300"}`}
                  />
                  {cardErrors.cvv && <p className="text-xs text-rose-600 mt-1">{cardErrors.cvv}</p>}
                </div>
              </div>
            </div>

            <label className="flex items-start gap-3 cursor-pointer">
              <input
                type="checkbox"
                checked={agreed}
                onChange={(e) => {
                  setAgreed(e.target.checked);
                  setCardErrors((errs) => ({ ...errs, agreed: undefined }));
                }}
                className="mt-1 h-5 w-5 rounded border-slate-300 text-emerald-600 focus:ring-emerald-500"
              />
              <span className="text-sm text-slate-700">I accept the terms and confirm my seat at this center.</span>
            </label>
            {cardErrors.agreed && <p className="text-xs text-rose-600">{cardErrors.agreed}</p>}

            <button
              type="submit"
              disabled={submitting}
              className="w-full rounded-2xl bg-emerald-600 px-5 py-3 text-sm font-bold text-white hover:bg-emerald-700 disabled:cursor-not-allowed disabled:opacity-60 inline-flex items-center justify-center gap-2"
            >
              {submitting ? <Loader2 className="h-4 w-4 animate-spin" /> : <ShieldCheck className="h-4 w-4" />}
              {submitting ? "Processing..." : "Pay & Confirm Seat"}
            </button>

            <div className="flex items-center justify-center gap-2 text-xs text-slate-500">
              <Lock className="h-3.5 w-3.5 text-slate-400" />
              Demo payment environment — no real credentials are accepted
            </div>
          </form>
        </section>
      )}
    </DashboardLayout>
  );
}
