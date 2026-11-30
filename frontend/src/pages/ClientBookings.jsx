import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Building2, CheckCircle2, Download, Eye, Loader2, RefreshCw } from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";
import CenterDetailsModal from "../components/CenterDetailsModal";
import { getId } from "../utils";
import { downloadFile } from "../services/files";

function formatMoney(value) {
  if (value === null || value === undefined || value === "") return "-";
  return `₹${Number(value).toLocaleString("en-IN")}`;
}

export default function ClientBookings() {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [bookings, setBookings] = useState([]);
  const [user, setUser] = useState(null);
  const [error, setError] = useState("");
  const [centerModal, setCenterModal] = useState(null);
  const [downloadingId, setDownloadingId] = useState(null);

  useEffect(() => {
    const token = localStorage.getItem("token");
    if (!token) {
      navigate("/login");
      return;
    }
    loadData();
  }, [navigate]);

  const loadData = async () => {
    try {
      setLoading(true);
      setError("");
      const [bookingsRes, userRes] = await Promise.all([
        api.get("/api/bookings"),
        api.get("/api/users/me"),
      ]);
      const allBookings = (bookingsRes.data || []).map((b) => ({ ...b, id: getId(b) }));
      const client = userRes.data;
      setUser(client);
      setBookings(allBookings.filter((b) => b.clientEmail === client?.email && b.status === "CONFIRMED"));
    } catch (err) {
      setError(err.response?.data || "Unable to load bookings");
    } finally {
      setLoading(false);
    }
  };

  const downloadAgreement = async (bookingId) => {
    try {
      setDownloadingId(bookingId);
      setError("");
      await downloadFile(`/api/agreements/booking/${bookingId}/pdf`, "incubify-agreement.pdf");
    } catch (err) {
      setError(typeof err === "string" ? err : err?.message || "Unable to download the agreement");
    } finally {
      setDownloadingId(null);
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

  return (
    <DashboardLayout role="client" user={user}>
      <PageHeader
        theme="client"
        eyebrow="Client Portal"
        title="My Bookings"
        description="View your confirmed seats and center allotments."
        actions={
          <button onClick={loadData} className="btn-secondary px-4 py-2">
            <RefreshCw className="h-4 w-4" /> Refresh
          </button>
        }
      />

      {error ? <div className="alert-error mb-4">{error}</div> : null}

      <section className="grid gap-5 md:grid-cols-2 xl:grid-cols-3">
        {loading ? (
          <div className="md:col-span-2 xl:col-span-3 rounded-2xl border border-slate-200 bg-slate-50 p-8 text-center text-slate-500">Loading bookings...</div>
        ) : bookings.length === 0 ? (
          <div className="md:col-span-2 xl:col-span-3 rounded-2xl border border-slate-200 bg-slate-50 p-8 text-center text-slate-500">No confirmed bookings yet.</div>
        ) : (
          bookings.map((booking) => (
            <article key={booking.id} className="border rounded-3xl overflow-hidden shadow-sm hover:shadow-md transition bg-white">
              <div className="p-5 space-y-3">
                <div className="flex items-center justify-between gap-2">
                  <h3 className="text-lg font-bold text-slate-900">{booking.centerName || "Center"}</h3>
                  <span className="rounded-full bg-emerald-100 px-3 py-1 text-xs font-semibold text-emerald-700">CONFIRMED</span>
                </div>

                <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4 space-y-2 text-sm">
                  <div className="flex justify-between">
                    <span className="text-slate-500">Seats</span>
                    <span className="font-semibold text-slate-900">{booking.seats || "-"}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-slate-500">Booking Date</span>
                    <span className="font-semibold text-slate-900">{booking.startDate ? new Date(booking.startDate).toLocaleDateString() : "-"}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-slate-500">End Date</span>
                    <span className="font-semibold text-slate-900">{booking.endDate ? new Date(booking.endDate).toLocaleDateString() : "-"}</span>
                  </div>
                  <div className="flex justify-between border-t border-slate-200 pt-2">
                    <span className="text-slate-700">Total Paid</span>
                    <span className="font-bold text-slate-900">{formatMoney(booking.totalPrice)}</span>
                  </div>
                </div>

                <div className="flex items-center justify-between pt-2">
                  <p className="text-xs text-slate-500">Booking ID: {booking.id}</p>
                  <div className="flex gap-2">
                    <button
                      onClick={() => downloadAgreement(booking.id)}
                      disabled={downloadingId === booking.id}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-brand-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
                    >
                      {downloadingId === booking.id ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Download className="h-3.5 w-3.5" />} Agreement PDF
                    </button>
                    <button onClick={() => viewCenter(booking.centerId)} className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50">
                      <Eye className="h-3.5 w-3.5" /> View Center
                    </button>
                  </div>
                </div>
              </div>
            </article>
          ))
        )}
      </section>

      {centerModal ? (
        <CenterDetailsModal center={centerModal} onClose={() => setCenterModal(null)} />
      ) : null}
    </DashboardLayout>
  );
}
