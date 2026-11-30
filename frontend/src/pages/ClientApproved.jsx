import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Building2, Loader2, RefreshCw } from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";

export default function ClientApproved() {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);
  const [approved, setApproved] = useState([]);
  const [error, setError] = useState("");
  const [user, setUser] = useState(null);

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
      const [requestsRes, userRes, bookingsRes] = await Promise.all([
        api.get("/api/requests/me"),
        api.get("/api/users/me"),
        api.get("/api/bookings"),
      ]);
      const requests = requestsRes.data || [];
      // A request turns CONVERTED once its dates are reserved; keep it visible until the payment is done or expires
      const unpaidCenters = new Set((bookingsRes.data || []).filter((b) => b.status === "PENDING").map((b) => b.centerId));
      setApproved(requests.filter((r) => r.status === "APPROVED" || (r.status === "CONVERTED" && unpaidCenters.has(r.centerId))));
      setUser(userRes.data);
    } catch (err) {
      setError(err.response?.data || "Unable to load approved centers");
    } finally {
      setLoading(false);
    }
  };

  const loadApproved = loadData;

  return (
    <DashboardLayout role="client" user={user}>
        <PageHeader
          theme="client"
          eyebrow="Client Portal"
          title="Approved Centers"
          description="Centers that have approved your booking requests. Proceed to payment to confirm your seat."
          actions={
            <button onClick={loadApproved} className="btn-secondary px-4 py-2">
              <RefreshCw className="h-4 w-4" /> Refresh
            </button>
          }
        />

        {error ? <div className="alert-error mb-4">{error}</div> : null}

        <section className="grid gap-5 md:grid-cols-2 xl:grid-cols-3">
          {loading ? (
            <div className="rounded-2xl border border-slate-200 bg-slate-50 p-8 text-center text-slate-500">Loading approved centers...</div>
          ) : approved.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-slate-50 p-8 text-center text-slate-500">No approved centers yet.</div>
          ) : (
            approved.map((req) => (
              <article key={req.id} className="border rounded-3xl overflow-hidden shadow-sm hover:shadow-md transition bg-white">
                <div className="h-44 bg-slate-100">
                  {req.centerImage ? (
                    <img src={req.centerImage} alt={req.centerName} className="h-full w-full object-cover" loading="lazy" />
                  ) : (
                    <div className="flex h-full items-center justify-center bg-gradient-to-br from-emerald-100 via-cyan-50 to-slate-100 text-slate-400">
                      <Building2 className="h-12 w-12" />
                    </div>
                  )}
                </div>

                <div className="p-5">
                  <h3 className="text-lg font-bold text-slate-900">{req.centerName}</h3>
                  <p className="mt-2 line-clamp-2 text-sm text-slate-600">{req.note || "No details provided."}</p>
                  <div className="mt-4">
                    <button
                      onClick={() => navigate(`/client/payment?requestId=${req.id}&centerId=${req.centerId}`)}
                      className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-bold text-white hover:bg-emerald-700 inline-flex items-center justify-center gap-2"
                    >
                      Payment & Confirm Your Seat
                    </button>
                  </div>
                </div>
              </article>
            ))
          )}
        </section>
    </DashboardLayout>
  );
}
