import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Building2, Clock3, Loader2, RefreshCw, Send, Wallet } from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";
import CenterDetailsModal from "../components/CenterDetailsModal";
import { getId } from "../utils";

const requestStatusColors = {
  PENDING: "bg-amber-100 text-amber-700",
  APPROVED: "bg-emerald-100 text-emerald-700",
  REJECTED: "bg-rose-100 text-rose-700",
  CANCELLED: "bg-slate-100 text-slate-700",
  CONVERTED: "bg-brand-100 text-brand-700",
};

export default function ClientRequests() {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);
  const [requests, setRequests] = useState([]);
  const [error, setError] = useState("");
  const [centerModal, setCenterModal] = useState(null);
  const [savingCancelId, setSavingCancelId] = useState("");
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
      const [requestsRes, userRes] = await Promise.all([
        api.get("/api/requests/me"),
        api.get("/api/users/me"),
      ]);
      setRequests(requestsRes.data || []);
      setUser(userRes.data);
    } catch (fetchError) {
      setError(fetchError.response?.data || "Unable to load requests");
    } finally {
      setLoading(false);
    }
  };

  const loadRequests = loadData;

  const viewCenterOwner = async (centerId) => {
    try {
      const centerResponse = await api.get(`/api/centers/${centerId}`);
      const center = { ...centerResponse.data, id: getId(centerResponse.data) };
      setCenterModal(center);
    } catch (profileError) {
      setError(profileError.response?.data || "Unable to load center details");
    }
  };

  const cancelRequest = async (requestId) => {
    try {
      setSavingCancelId(requestId);
      setError("");
      await api.put(`/api/requests/${requestId}/cancel`);
      await loadRequests();
    } catch (cancelError) {
      setError(cancelError.response?.data || "Unable to cancel request");
    } finally {
      setSavingCancelId("");
    }
  };

  return (
    <DashboardLayout role="client" user={user}>
        <PageHeader
          theme="client"
          eyebrow="Client Portal"
          title="My Requests"
          description="Track every center request from one simple page."
          actions={
            <button onClick={loadRequests} className="btn-secondary px-4 py-2">
              <RefreshCw className="h-4 w-4" /> Refresh
            </button>
          }
        />

        {error ? <div className="alert-error mb-4">{error}</div> : null}

        <section className="card p-6">
          <div className="flex items-center justify-between gap-3 mb-5">
            <div>
              <h2 className="text-xl font-bold text-slate-900">Request History</h2>
              <p className="text-sm text-slate-500">Accepted, pending, and rejected requests are shown here.</p>
            </div>
            <Clock3 className="h-5 w-5 text-emerald-600" />
          </div>

          {loading ? (
            <div className="rounded-2xl border border-slate-200 bg-slate-50 p-8 text-center text-slate-500">
              <Loader2 className="mx-auto mb-3 h-5 w-5 animate-spin" />
              Loading requests...
            </div>
          ) : requests.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-slate-50 p-8 text-center text-slate-500">
              No requests submitted yet.
            </div>
          ) : (
            <div className="space-y-4">
              {requests.map((request) => (
                <article key={request.id} className="card-hover p-5">
                  <div className="flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <h3 className="text-lg font-bold text-slate-900">{request.centerName || "Center request"}</h3>
                        <span className={`rounded-full px-3 py-1 text-xs font-semibold ${requestStatusColors[request.status] || "bg-slate-100 text-slate-700"}`}>
                          {request.status || "PENDING"}
                        </span>
                      </div>
                      <p className="mt-1 text-sm text-slate-500">{request.createdAt ? new Date(request.createdAt).toLocaleString() : "Recently"}</p>
                      {request.note ? <p className="mt-2 text-sm text-slate-700">{request.note}</p> : null}
                    </div>

                    <div className="flex flex-col gap-2 sm:flex-row">
                      <button onClick={() => viewCenterOwner(request.centerId)} className="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 inline-flex items-center justify-center gap-2 transition-all hover:border-brand-300 hover:text-brand-700">
                        <Building2 className="h-4 w-4" /> View Center Info
                      </button>
                      {request.status === "APPROVED" ? (
                        <button
                          onClick={() => navigate(`/client/payment?requestId=${request.id}&centerId=${request.centerId}`)}
                          className="rounded-xl bg-brand-600 px-4 py-2 text-sm font-bold text-white hover:bg-brand-700 inline-flex items-center justify-center gap-2 transition-all shadow-sm hover:shadow-md"
                        >
                          <Wallet className="h-4 w-4" /> Payment & Confirm Your Seat
                        </button>
                      ) : null}
                      {(request.status === "PENDING" || request.status === "APPROVED") ? (
                        <button
                          onClick={() => cancelRequest(request.id)}
                          disabled={savingCancelId === request.id}
                          className="rounded-xl bg-rose-600 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-700 disabled:cursor-not-allowed disabled:opacity-60 inline-flex items-center justify-center gap-2 transition-all shadow-sm hover:shadow-md"
                        >
                          <Send className="h-4 w-4 rotate-180" />
                          {savingCancelId === request.id ? "Cancelling..." : "Cancel Request"}
                        </button>
                      ) : null}
                    </div>
                  </div>
                </article>
              ))}
            </div>
          )}
        </section>

      {centerModal ? (
        <CenterDetailsModal center={centerModal} onClose={() => setCenterModal(null)} />
      ) : null}
    </DashboardLayout>
  );
}
