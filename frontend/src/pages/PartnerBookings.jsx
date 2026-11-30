import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Building2, CheckCircle2, Eye, Loader2, RefreshCw, User, X } from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";
import CenterDetailsModal from "../components/CenterDetailsModal";
import { getId } from "../utils";

function formatMoney(value) {
  if (value === null || value === undefined || value === "") return "-";
  return `₹${Number(value).toLocaleString("en-IN")}`;
}

export default function PartnerBookings() {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [bookings, setBookings] = useState([]);
  const [user, setUser] = useState(null);
  const [error, setError] = useState("");
  const [centerModal, setCenterModal] = useState(null);
  const [clientModal, setClientModal] = useState(null);

  useEffect(() => {
    const token = localStorage.getItem("partnerToken");
    if (!token || token === "null" || token === "undefined") {
      localStorage.removeItem("partnerToken");
      navigate("/partner/login");
      return;
    }
    loadData();
  }, [navigate]);

  const loadData = async () => {
    try {
      setLoading(true);
      setError("");
      const [centersRes, userRes] = await Promise.all([
        api.get("/api/centers/partner"),
        api.get("/api/users/me"),
      ]);
      const partnerCenters = (centersRes.data || []).map((c) => ({ ...c, id: getId(c) }));
      setUser(userRes.data);

      if (partnerCenters.length === 0) {
        setBookings([]);
        return;
      }

      const bookingsPromises = partnerCenters.map((center) =>
        api.get(`/api/bookings/center/${center.id}`).then((res) => (res.data || []).map((b) => ({ ...b, id: getId(b) }))).catch(() => [])
      );
      const bookingsArrays = await Promise.all(bookingsPromises);
      const allBookings = bookingsArrays.flat();
      setBookings(allBookings.filter((b) => b.status === "CONFIRMED"));
    } catch (err) {
      console.error(err);
      if (err.response?.status === 400 || err.response?.status === 401 || err.response?.status === 403) {
        localStorage.removeItem("partnerToken");
        navigate("/partner/login");
        return;
      }
      setError(err.response?.data || "Unable to load confirmed bookings");
    } finally {
      setLoading(false);
    }
  };

  const viewCenter = async (centerId) => {
    try {
      const response = await api.get(`/api/centers/${centerId}`);
      const center = { ...response.data, id: getId(response.data) };
      setCenterModal(center);
    } catch (err) {
      setError(err.response?.data || "Unable to load center details");
    }
  };

  const viewClient = async (clientId) => {
    try {
      const response = await api.get(`/api/users/${clientId}`);
      setClientModal(response.data || null);
    } catch (err) {
      setError(err.response?.data || "Unable to load client details");
    }
  };

  return (
    <DashboardLayout role="partner" user={user}>
      <PageHeader
        theme="partner"
        eyebrow="Partner Portal"
        title="Confirmed Bookings"
        description="View all confirmed seat allotments across your centers."
        actions={
          <button onClick={loadData} className="btn-secondary px-4 py-2">
            <RefreshCw className="h-4 w-4" /> Refresh
          </button>
        }
      />

      {error ? <div className="alert-error mb-4">{error}</div> : null}

      <section className="rounded-3xl bg-white p-6 shadow-sm border border-slate-200">
        {loading ? (
          <div className="rounded-2xl border border-slate-200 bg-slate-50 p-8 text-center text-slate-500">Loading confirmed bookings...</div>
        ) : bookings.length === 0 ? (
          <div className="rounded-2xl border border-dashed border-slate-200 bg-slate-50 p-8 text-center">
            <CheckCircle2 className="mx-auto mb-3 h-8 w-8 text-slate-300" />
            <p className="font-medium text-slate-600">No confirmed bookings yet</p>
            <p className="mt-1 text-sm text-slate-400">Confirmed allotments will appear here once clients accept terms.</p>
          </div>
        ) : (
          <div className="space-y-4">
            {bookings.map((booking) => (
              <div key={booking.id} className="flex flex-col gap-3 rounded-xl border border-slate-100 bg-slate-50/50 p-4 md:flex-row md:items-center md:justify-between">
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <p className="font-semibold text-slate-900">{booking.centerName || "Center"}</p>
                    <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-[10px] font-bold text-emerald-700 uppercase tracking-wide">Confirmed</span>
                  </div>
                  <p className="text-sm text-slate-500 inline-flex items-center gap-2">
                    <User className="h-4 w-4" /> {booking.clientName || "Client"}
                  </p>
                  <p className="text-sm text-slate-500">
                    {booking.startDate ? new Date(booking.startDate).toLocaleDateString() : "-"} · {booking.seats || "-"} seats · {booking.endDate ? new Date(booking.endDate).toLocaleDateString() : "-"}
                  </p>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <span className="text-sm font-bold text-slate-900">{formatMoney(booking.totalPrice)}</span>
                  <button onClick={() => viewCenter(booking.centerId)} className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 inline-flex items-center gap-1.5">
                    <Eye className="h-3.5 w-3.5" /> Center
                  </button>
                  <button onClick={() => viewClient(booking.clientId)} className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 inline-flex items-center gap-1.5">
                    <User className="h-3.5 w-3.5" /> Client
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {centerModal ? (
        <CenterDetailsModal center={centerModal} onClose={() => setCenterModal(null)} canRefreshLocality />
      ) : null}

      {clientModal ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 p-4 backdrop-blur-sm">
          <div className="w-full max-w-md rounded-3xl bg-white p-6 shadow-2xl">
            <div className="mb-4 flex items-start justify-between">
              <div className="flex items-center gap-4">
                <div className="h-14 w-14 rounded-full bg-slate-200 flex items-center justify-center overflow-hidden border border-slate-300">
                  {clientModal.profilePicture ? (
                    <img src={clientModal.profilePicture} alt={clientModal.name} className="h-full w-full object-cover" loading="lazy" />
                  ) : (
                    <User className="h-7 w-7 text-slate-500" />
                  )}
                </div>
                <div>
                  <p className="text-xs font-semibold uppercase tracking-[0.2em] text-partner-600">Client Profile</p>
                  <h2 className="text-xl font-black text-slate-900">{clientModal.name}</h2>
                </div>
              </div>
              <button onClick={() => setClientModal(null)} className="rounded-full p-2 text-slate-500 hover:bg-slate-100">
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="space-y-2 text-sm">
              <div className="rounded-xl bg-slate-50 p-3"><span className="text-slate-500">Email:</span> {clientModal.email}</div>
              <div className="rounded-xl bg-slate-50 p-3"><span className="text-slate-500">Phone:</span> {clientModal.phone || "-"}</div>
              <div className="rounded-xl bg-slate-50 p-3"><span className="text-slate-500">Status:</span> {clientModal.status ? "Active" : "Inactive"}</div>
              <div className="rounded-xl bg-slate-50 p-3"><span className="text-slate-500">Registered:</span> {clientModal.createdAt ? new Date(clientModal.createdAt).toLocaleDateString() : "-"}</div>
            </div>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
