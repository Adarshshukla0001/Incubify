import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Building2, CheckCircle2, Eye, Loader2, RefreshCw, Search } from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";
import CenterDetailsModal from "../components/CenterDetailsModal";
import { getId } from "../utils";

function formatMoney(value) {
  if (value === null || value === undefined || value === "") return "-";
  return `₹${Number(value).toLocaleString("en-IN")}`;
}

export default function AdminBookings() {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [bookings, setBookings] = useState([]);
  const [user, setUser] = useState(null);
  const [error, setError] = useState("");
  const [query, setQuery] = useState("");
  const [centerModal, setCenterModal] = useState(null);

  useEffect(() => {
    const token = localStorage.getItem("token");
    if (!token) {
      navigate("/admin/login");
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
      setBookings((bookingsRes.data || []).map((b) => ({ ...b, id: getId(b) })));
      setUser(userRes.data);
    } catch (err) {
      setError(err.response?.data || "Unable to load bookings");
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

  const confirmedBookings = useMemo(() => {
    const q = query.toLowerCase();
    return bookings
      .filter((b) => b.status === "CONFIRMED")
      .filter((b) =>
        (b.centerName || "").toLowerCase().includes(q) ||
        (b.clientName || "").toLowerCase().includes(q) ||
        (b.clientEmail || "").toLowerCase().includes(q)
      );
  }, [bookings, query]);

  return (
    <DashboardLayout role="admin" adminActive="bookings" user={user}>
      <PageHeader
        theme="admin"
        eyebrow="Admin Panel"
        title="Confirmed Bookings"
        description="Platform-wide confirmed seat allotments."
        actions={
          <div className="card flex items-center gap-2 px-4 py-2.5">
            <Search size={18} className="text-slate-400" />
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search bookings..."
              className="w-full bg-transparent text-sm outline-none md:w-52"
            />
          </div>
        }
      />

      {error ? <div className="alert-error mb-4">{error}</div> : null}

      <section className="rounded-3xl bg-white p-6 shadow-sm border border-slate-200">
        {loading ? (
          <div className="rounded-2xl border border-slate-200 bg-slate-50 p-8 text-center text-slate-500">Loading bookings...</div>
        ) : confirmedBookings.length === 0 ? (
          <div className="rounded-2xl border border-dashed border-slate-200 bg-slate-50 p-8 text-center">
            <CheckCircle2 className="mx-auto mb-3 h-8 w-8 text-slate-300" />
            <p className="font-medium text-slate-600">No confirmed bookings yet</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full text-sm">
              <thead className="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-600">
                <tr>
                  <th className="px-4 py-3">Center</th>
                  <th className="px-4 py-3">Client</th>
                  <th className="px-4 py-3">Seats</th>
                  <th className="px-4 py-3">Start</th>
                  <th className="px-4 py-3">End</th>
                  <th className="px-4 py-3 text-right">Amount</th>
                  <th className="px-4 py-3 text-center">Action</th>
                </tr>
              </thead>
              <tbody>
                {confirmedBookings.map((booking) => (
                  <tr key={booking.id} className="border-t border-slate-100 hover:bg-slate-50/80">
                    <td className="px-4 py-3 font-semibold text-slate-900">{booking.centerName || "-"}</td>
                    <td className="px-4 py-3 text-slate-700">
                      <div className="flex flex-col">
                        <span>{booking.clientName || "-"}</span>
                        <span className="text-xs text-slate-500">{booking.clientEmail || ""}</span>
                      </div>
                    </td>
                    <td className="px-4 py-3 text-slate-700">{booking.seats || "-"}</td>
                    <td className="px-4 py-3 text-slate-700">{booking.startDate ? new Date(booking.startDate).toLocaleDateString() : "-"}</td>
                    <td className="px-4 py-3 text-slate-700">{booking.endDate ? new Date(booking.endDate).toLocaleDateString() : "-"}</td>
                    <td className="px-4 py-3 text-right font-semibold text-slate-900">{formatMoney(booking.totalPrice)}</td>
                    <td className="px-4 py-3 text-center">
                      <button onClick={() => viewCenter(booking.centerId)} className="inline-flex items-center gap-1 rounded-lg bg-cyan-50 px-3 py-1.5 text-xs font-semibold text-cyan-700 hover:bg-cyan-100">
                        <Eye className="h-3 w-3" /> View Center
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {centerModal ? (
        <CenterDetailsModal center={centerModal} onClose={() => setCenterModal(null)} canRefreshLocality />
      ) : null}
    </DashboardLayout>
  );
}
