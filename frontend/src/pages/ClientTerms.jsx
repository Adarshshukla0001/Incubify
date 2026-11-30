import { useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { CheckCircle2, Download, Loader2, ShieldCheck, X } from "lucide-react";
import api from "../services/api";
import { downloadFile } from "../services/files";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";

const STEPS = ["Select", "Payment", "Agreement", "Done"];

function formatDate(value) {
  return value ? new Date(value).toLocaleDateString() : "-";
}

/** Step 3 of the booking: the agreement that was generated after the payment was verified. */
export default function ClientTerms() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const bookingId = searchParams.get("bookingId");

  const [loading, setLoading] = useState(true);
  const [downloading, setDownloading] = useState(false);
  const [error, setError] = useState("");
  const [booking, setBooking] = useState(null);
  const [agreement, setAgreement] = useState(null);

  useEffect(() => {
    if (!bookingId) {
      setError("Missing booking ID");
      setLoading(false);
      return;
    }
    const load = async () => {
      try {
        setLoading(true);
        setError("");
        const bookingRes = await api.get(`/api/bookings/${bookingId}`);
        setBooking(bookingRes.data);
        if (bookingRes.data?.status === "CONFIRMED" || bookingRes.data?.status === "COMPLETED") {
          const agreementRes = await api.get(`/api/agreements/booking/${bookingId}`);
          setAgreement(agreementRes.data);
        }
      } catch (err) {
        setError(typeof err.response?.data === "string" ? err.response.data : "Unable to load the agreement");
      } finally {
        setLoading(false);
      }
    };
    load();
  }, [bookingId]);

  const handleDownload = async () => {
    try {
      setDownloading(true);
      setError("");
      await downloadFile(`/api/agreements/booking/${bookingId}/pdf`, "incubify-agreement.pdf");
    } catch (err) {
      setError(err?.message || "Unable to download the agreement");
    } finally {
      setDownloading(false);
    }
  };

  const confirmed = booking && (booking.status === "CONFIRMED" || booking.status === "COMPLETED");
  const currentStep = confirmed ? 3 : 1;

  return (
    <DashboardLayout role="client" user={null}>
      <PageHeader
        theme="client"
        eyebrow="Client Portal"
        title="Booking Agreement"
        description="Your digital agreement is generated automatically once the payment is verified."
        actions={
          <button onClick={() => navigate("/client/bookings")} className="btn-secondary px-4 py-2">
            <X className="h-4 w-4" /> Close
          </button>
        }
      />

      <ol className="mb-6 flex flex-wrap items-center gap-2 text-xs font-semibold">
        {STEPS.map((label, index) => (
          <li
            key={label}
            className={`rounded-full px-3 py-1 ${index <= currentStep ? "bg-emerald-100 text-emerald-700" : "bg-slate-100 text-slate-500"}`}
          >
            {index + 1}. {label}
          </li>
        ))}
      </ol>

      {error ? <div className="alert-error mb-6">{error}</div> : null}

      {loading ? (
        <section className="flex items-center justify-center py-20">
          <Loader2 className="h-8 w-8 animate-spin text-emerald-600" />
        </section>
      ) : null}

      {!loading && booking && !confirmed ? (
        <div className="card p-6 space-y-3">
          <p className="text-sm text-slate-700">
            This booking is <strong>{booking.status}</strong> and the payment has not been completed, so there is no
            agreement yet.
          </p>
          <button onClick={() => navigate("/client/approved")} className="btn-primary px-4 py-2">
            Go to my approved requests
          </button>
        </div>
      ) : null}

      {!loading && confirmed ? (
        <section className="grid gap-6 xl:grid-cols-2">
          <div className="card p-6 space-y-5">
            <div className="flex items-center gap-3">
              <div className="h-10 w-10 rounded-2xl bg-brand-50 flex items-center justify-center">
                <CheckCircle2 className="h-5 w-5 text-brand-600" />
              </div>
              <div>
                <p className="text-xs text-slate-500 uppercase tracking-wide">Seat confirmed</p>
                <p className="text-lg font-bold text-slate-900">{booking.centerName}</p>
              </div>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4 space-y-2 text-sm">
              <div className="flex justify-between">
                <span className="text-slate-500">Agreement No.</span>
                <span className="font-semibold text-slate-900">{agreement?.agreementNumber || "-"}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Plan</span>
                <span className="font-semibold text-slate-900">{booking.duration || "-"}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Start Date</span>
                <span className="font-semibold text-slate-900">{formatDate(booking.startDate)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">End Date</span>
                <span className="font-semibold text-slate-900">{formatDate(booking.endDate)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Seats</span>
                <span className="font-semibold text-slate-900">{booking.seats || "-"}</span>
              </div>
              <div className="flex justify-between border-t border-slate-200 pt-2">
                <span className="text-slate-700">Total Paid</span>
                <span className="font-bold text-slate-900">₹{Number(booking.totalPrice || 0).toLocaleString("en-IN")}</span>
              </div>
            </div>

            <div className="flex flex-wrap gap-3">
              <button onClick={handleDownload} disabled={downloading || !agreement} className="btn-primary px-4 py-2">
                {downloading ? <Loader2 className="h-4 w-4 animate-spin" /> : <Download className="h-4 w-4" />} Download agreement (PDF)
              </button>
              <button onClick={() => navigate("/client/bookings")} className="btn-secondary px-4 py-2">
                View my bookings
              </button>
            </div>
          </div>

          <div className="card p-6 space-y-4">
            <div className="flex items-center gap-3">
              <div className="h-10 w-10 rounded-2xl bg-cyan-50 flex items-center justify-center">
                <ShieldCheck className="h-5 w-5 text-cyan-600" />
              </div>
              <div>
                <p className="text-xs text-slate-500 uppercase tracking-wide">Terms accepted</p>
                <p className="text-sm font-semibold text-slate-900">
                  {agreement?.clientAcceptedAt ? new Date(agreement.clientAcceptedAt).toLocaleString() : "-"}
                </p>
              </div>
            </div>
            <div className="h-80 overflow-y-auto rounded-2xl border border-slate-200 bg-slate-50 p-4 text-sm text-slate-700 whitespace-pre-line">
              {agreement?.termsText || ""}
            </div>
          </div>
        </section>
      ) : null}
    </DashboardLayout>
  );
}
