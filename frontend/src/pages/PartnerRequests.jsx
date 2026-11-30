import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { CheckCircle2, Clock3, Loader2, RefreshCw, User, X } from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";

export default function PartnerRequests() {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [savingId, setSavingId] = useState(null);
  const [requests, setRequests] = useState([]);
  const [error, setError] = useState("");
  const [clientModal, setClientModal] = useState(null);
  const [detailsModal, setDetailsModal] = useState(null);
  const [user, setUser] = useState(null);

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

      const [requestsRes, userRes] = await Promise.all([
        api.get("/api/requests/partner"),
        api.get("/api/users/me")
      ]);

      const allRequests = requestsRes.data || [];
      setUser(userRes.data);
      setRequests(allRequests);
    } catch (fetchError) {
      if (fetchError.response?.status === 400 || fetchError.response?.status === 401 || fetchError.response?.status === 403) {
        localStorage.removeItem("partnerToken");
        navigate("/partner/login");
        return;
      }
      setError(fetchError.response?.data || "Unable to load booking requests");
    } finally {
      setLoading(false);
    }
  };

  const approve = async (requestId) => {
    try {
      setSavingId(requestId);
      await api.put(`/api/requests/${requestId}/approve`);
      await loadData();
    } catch (approveError) {
      setError(approveError.response?.data || "Unable to approve request");
    } finally {
      setSavingId(null);
    }
  };

  const reject = async (requestId) => {
    try {
      setSavingId(requestId);
      await api.put(`/api/requests/${requestId}/reject`);
      await loadData();
    } catch (rejectError) {
      setError(rejectError.response?.data || "Unable to reject request");
    } finally {
      setSavingId(null);
    }
  };

  const viewClient = async (clientId) => {
    try {
      const response = await api.get(`/api/users/${clientId}`);
      setClientModal(response.data || null);
    } catch (profileError) {
      setError(profileError.response?.data || "Unable to load client profile");
    }
  };

  const pendingCount = requests.filter((request) => request.status === "PENDING").length;

  return (
    <DashboardLayout role="partner" user={user}>
        <PageHeader
          theme="partner"
          eyebrow="Partner Portal"
          title="Booking Requests"
          description="Client requests for your centers appear here. Accept or reject each one from this page."
          action={{
            label: "Refresh",
            icon: <RefreshCw className="h-4 w-4" />,
            onClick: loadData
          }}
        />

        {error ? <div className="mb-4 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div> : null}

        <section className="mb-6 grid gap-4 sm:grid-cols-3">
          <div className="rounded-3xl bg-white p-5 shadow-sm border border-slate-200">
            <p className="text-sm text-slate-500">Total Requests</p>
            <p className="mt-2 text-3xl font-bold text-slate-900">{requests.length}</p>
          </div>
          <div className="rounded-3xl bg-white p-5 shadow-sm border border-slate-200">
            <p className="text-sm text-slate-500">Pending</p>
            <p className="mt-2 text-3xl font-bold text-amber-600">{pendingCount}</p>
          </div>
          <div className="rounded-3xl bg-white p-5 shadow-sm border border-slate-200">
            <p className="text-sm text-slate-500">Approved / Rejected</p>
            <p className="mt-2 text-3xl font-bold text-cyan-600">{requests.length - pendingCount}</p>
          </div>
        </section>

        <section className="rounded-3xl bg-white p-6 shadow-sm border border-slate-200">
          <div className="flex items-center justify-between gap-3 mb-5">
            <div>
              <h2 className="text-xl font-bold text-slate-900">Client Requests</h2>
              <p className="text-sm text-slate-500">Each request is tied to a center you own.</p>
            </div>
            <CheckCircle2 className="h-5 w-5 text-cyan-600" />
          </div>

          {loading ? (
            <div className="rounded-2xl border border-slate-200 bg-slate-50 p-8 text-center text-slate-500">Loading booking requests...</div>
          ) : requests.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-slate-50 p-8 text-center text-slate-500">No client booking requests yet.</div>
          ) : (
            <div className="space-y-4">
              {requests.map((request) => (
                <article key={request.id} className="card-hover p-5">
                  <div className="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
                    <div className="space-y-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <h3 className="text-lg font-bold text-slate-900">{request.centerName || "Center request"}</h3>
                        <span className={`rounded-full px-3 py-1 text-xs font-semibold ${request.status === "APPROVED" ? "bg-emerald-100 text-emerald-700" : request.status === "REJECTED" ? "bg-rose-100 text-rose-700" : "bg-amber-100 text-amber-700"}`}>
                          {request.status || "PENDING"}
                        </span>
                      </div>

                      <div className="flex flex-wrap items-center gap-3 text-sm text-slate-500">
                        <span className="inline-flex items-center gap-2"><User className="h-4 w-4" /> {request.clientName || "Client"}</span>
                        <span className="inline-flex items-center gap-2"><Clock3 className="h-4 w-4" /> {request.createdAt ? new Date(request.createdAt).toLocaleString() : "Recently"}</span>
                      </div>

                      {request.note ? <p className="max-w-3xl text-sm text-slate-700">{request.note}</p> : null}
                    </div>

                    <div className="flex flex-wrap items-center gap-2">
                      <button onClick={() => viewClient(request.clientId)} className="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 transition-all hover:border-brand-300 hover:text-brand-700">
                        View Profile
                      </button>
                      <button onClick={() => setDetailsModal(request)} className="rounded-xl border border-cyan-300 bg-cyan-50 px-4 py-2 text-sm font-semibold text-cyan-700 hover:bg-cyan-100 transition-all">
                        View Details & Requirements
                      </button>
                      {request.status === "PENDING" ? (
                        <>
                          <button
                            onClick={() => approve(request.id)}
                            disabled={savingId === request.id}
                            className="rounded-xl bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60 transition-all shadow-sm hover:shadow-md"
                          >
                            Accept
                          </button>
                          <button
                            onClick={() => reject(request.id)}
                            disabled={savingId === request.id}
                            className="rounded-xl bg-rose-500 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-600 disabled:opacity-60 transition-all shadow-sm hover:shadow-md"
                          >
                            Reject
                          </button>
                        </>
                      ) : null}
                    </div>
                  </div>
                </article>
              ))}
            </div>
          )}
        </section>

      {clientModal ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 p-4 backdrop-blur-sm">
          <div className="w-full max-w-md rounded-3xl bg-white p-6 shadow-2xl">
            <div className="mb-4 flex items-start justify-between">
              <div className="flex items-center gap-4">
                <div className="h-16 w-16 rounded-full bg-slate-200 flex items-center justify-center overflow-hidden border border-slate-300">
                  {clientModal.profilePicture ? (
                    <img src={clientModal.profilePicture} alt={clientModal.name} className="h-full w-full object-cover" loading="lazy" />
                  ) : (
                    <User className="h-8 w-8 text-slate-500" />
                  )}
                </div>
                <div>
                  <p className="text-xs font-semibold uppercase tracking-[0.2em] text-cyan-600">Client Profile</p>
                  <h2 className="text-2xl font-black text-slate-900">{clientModal.name}</h2>
                </div>
              </div>
              <button onClick={() => setClientModal(null)} className="rounded-full p-2 text-slate-500 hover:bg-slate-100">
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="space-y-3 text-sm text-slate-700">
              <div className="rounded-2xl bg-slate-50 p-4">
                <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Email</p>
                <p className="font-medium">{clientModal.email || "-"}</p>
              </div>
              <div className="rounded-2xl bg-slate-50 p-4">
                <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Phone</p>
                <p className="font-medium">{clientModal.phone || "-"}</p>
              </div>
              <div className="rounded-2xl bg-slate-50 p-4">
                <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Status</p>
                <p className={`font-medium ${clientModal.status ? "text-emerald-600" : "text-rose-600"}`}>{clientModal.status ? "Active" : "Inactive"}</p>
              </div>
              <div className="rounded-2xl bg-slate-50 p-4">
                <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Registered On</p>
                <p className="font-medium">{clientModal.createdAt ? new Date(clientModal.createdAt).toLocaleString() : "-"}</p>
              </div>
            </div>
          </div>
        </div>
      ) : null}

      {/* Request Details Modal */}
      {detailsModal ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 p-4 backdrop-blur-sm">
          <div className="w-full max-w-3xl max-h-[90vh] overflow-y-auto rounded-3xl bg-white p-6 shadow-2xl">
            <div className="mb-6 flex items-start justify-between">
              <div>
                <p className="text-xs font-semibold uppercase tracking-[0.2em] text-cyan-600">Request Details</p>
                <h2 className="text-2xl font-black text-slate-900">{detailsModal.centerName}</h2>
              </div>
              <button onClick={() => setDetailsModal(null)} className="rounded-full p-2 text-slate-500 hover:bg-slate-100">
                <X className="h-6 w-6" />
              </button>
            </div>

            <div className="space-y-6">
              {/* Startup Information */}
              <div>
                <h3 className="text-lg font-bold text-slate-900 mb-4">Startup Information</h3>
                <div className="grid gap-4 sm:grid-cols-2">
                  <div className="sm:col-span-2">
                    <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Startup / Company Name</p>
                    <p className="font-medium text-slate-900">{detailsModal.startupName || "-"}</p>
                  </div>
                  <div>
                    <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Industry</p>
                    <p className="font-medium text-slate-900">{detailsModal.industry || "-"}</p>
                  </div>
                  <div>
                    <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Team Size</p>
                    <p className="font-medium text-slate-900">{detailsModal.teamSize || "-"}</p>
                  </div>
                  <div className="sm:col-span-2">
                    <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Startup Description</p>
                    <p className="font-medium text-slate-900">{detailsModal.startupDescription || "-"}</p>
                  </div>
                </div>
              </div>

              {/* Incubation Requirements */}
              <div>
                <h3 className="text-lg font-bold text-slate-900 mb-4">Incubation Requirements</h3>
                <div className="grid gap-4 sm:grid-cols-2">
                  <div>
                    <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Seats Required</p>
                    <p className="font-medium text-slate-900">{detailsModal.seatsRequired || "-"}</p>
                  </div>
                  <div>
                    <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Duration</p>
                    <p className="font-medium text-slate-900">{detailsModal.duration || "-"}</p>
                  </div>
                  <div className="sm:col-span-2">
                    <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Preferred Joining Date</p>
                    <p className="font-medium text-slate-900">{detailsModal.preferredJoiningDate || "-"}</p>
                  </div>
                  <div className="sm:col-span-2">
                    <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Additional Requirements</p>
                    <p className="font-medium text-slate-900">{detailsModal.additionalRequirements || "-"}</p>
                  </div>
                </div>
              </div>

              {detailsModal.note && (
                <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                  <p className="text-xs text-slate-500 uppercase tracking-wide mb-1">Additional Note</p>
                  <p className="font-medium text-slate-900">{detailsModal.note}</p>
                </div>
              )}
            </div>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
