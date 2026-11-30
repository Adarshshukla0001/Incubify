import { useEffect, useRef, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import {
  Building2,
  CheckCircle2,
  Clock3,
  TrendingUp,
  User,
  X,
} from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";
import StatCard from "../components/StatCard";

export default function PartnerDashboard() {
  const navigate = useNavigate();
  const location = useLocation();
  const requestsSectionRef = useRef(null);
  const [centers, setCenters] = useState([]);
  const [requests, setRequests] = useState([]);
  const [loading, setLoading] = useState(true);
  const [clientModal, setClientModal] = useState(null);
  const [profile, setProfile] = useState(null);

  useEffect(() => {
    const token = localStorage.getItem("partnerToken");
    if (!token || token === "null" || token === "undefined") {
      localStorage.removeItem("partnerToken");
      navigate("/partner/login");
      return;
    }
    loadPartnerData();
  }, [navigate]);

  useEffect(() => {
    const query = new URLSearchParams(location.search);
    if (query.get("tab") === "requests" && requestsSectionRef.current) {
      requestsSectionRef.current.scrollIntoView({ behavior: "smooth", block: "start" });
    }
  }, [location.search, requests.length]);

  const loadPartnerData = async () => {
    try {
      setLoading(true);
      const [centersRes, profileRes] = await Promise.all([
        api.get("/api/centers/partner"),
        api.get("/api/users/me"),
      ]);
      const partnerCenters = centersRes.data || [];
      setCenters(partnerCenters);
      setProfile(profileRes.data);

      const requestsPromises = partnerCenters.map((c) =>
        api.get(`/api/requests/center/${c.id}/partner`).then((r) => r.data || []).catch(() => [])
      );
      const requestsArrays = await Promise.all(requestsPromises);
      setRequests(requestsArrays.flat());
    } catch (err) {
      console.error(err);
      if (err.response?.status === 400 || err.response?.status === 401 || err.response?.status === 403) {
        localStorage.removeItem("partnerToken");
        navigate("/partner/login");
      }
    } finally {
      setLoading(false);
    }
  };

  const approve = async (id) => {
    try {
      await api.put(`/api/requests/${id}/approve`);
      await loadPartnerData();
    } catch (err) {
      console.error(err);
    }
  };

  const reject = async (id) => {
    try {
      await api.put(`/api/requests/${id}/reject`);
      await loadPartnerData();
    } catch (err) {
      console.error(err);
    }
  };

  const viewClient = async (clientId) => {
    try {
      const res = await api.get(`/api/users/${clientId}`);
      setClientModal(res.data);
    } catch (err) {
      console.error(err);
    }
  };

  const pendingCount = requests.filter((r) => r.status === "PENDING").length;
  const approvedCount = requests.filter((r) => r.status === "APPROVED").length;

  const stats = [
    { label: "Active Centers", value: centers.length, icon: Building2, accent: "partner" },
    { label: "Total Requests", value: requests.length, icon: CheckCircle2, accent: "partner" },
    { label: "Pending Review", value: pendingCount, icon: Clock3, accent: "amber" },
    { label: "Approved", value: approvedCount, icon: TrendingUp, accent: "brand" },
  ];

  return (
    <DashboardLayout role="partner" user={profile}>
      <PageHeader
        theme="partner"
        eyebrow="Partner Portal"
        title="Dashboard"
        description="Manage your centers, respond to founder requests, and grow your incubation ecosystem."
        actions={
          <button onClick={() => navigate("/partner/centers")} className="btn-partner px-4 py-2">
            Manage Centers
          </button>
        }
      />

      <section className="mb-8 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {stats.map((s) => (
          <StatCard
            key={s.label}
            label={s.label}
            value={s.value}
            icon={s.icon}
            accent={s.accent}
            loading={loading}
          />
        ))}
      </section>

      <section className="grid gap-6 xl:grid-cols-3">
        <div ref={requestsSectionRef} id="booking-requests" className="card scroll-mt-6 p-6 xl:col-span-2">
          <div className="mb-5 flex items-center justify-between">
            <div>
              <h2 className="text-lg font-bold text-slate-900">Recent Booking Requests</h2>
              <p className="text-sm text-slate-500">Accept or reject client requests for your centers.</p>
            </div>
            <button
              onClick={() => navigate("/partner/requests")}
              className="text-sm font-semibold text-partner-600 hover:underline"
            >
              View All
            </button>
          </div>

          <div className="space-y-3">
            {loading ? (
              <div className="rounded-xl bg-slate-50 p-6 text-center text-sm text-slate-500">
                Loading requests...
              </div>
            ) : requests.length === 0 ? (
              <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 p-8 text-center">
                <CheckCircle2 className="mx-auto mb-3 h-8 w-8 text-slate-300" />
                <p className="font-medium text-slate-600">No booking requests yet</p>
                <p className="mt-1 text-sm text-slate-400">Requests will appear when clients apply to your centers.</p>
              </div>
            ) : (
              requests.slice(0, 5).map((r) => (
                <div
                  key={r.id}
                  className="flex flex-col gap-3 rounded-xl border border-slate-100 bg-slate-50/50 p-4 md:flex-row md:items-center md:justify-between"
                >
                  <div>
                    <p className="font-semibold text-slate-900">{r.centerName}</p>
                    <p className="text-sm text-slate-500">
                      {r.clientName} · {r.createdAt ? new Date(r.createdAt).toLocaleDateString() : ""}
                    </p>
                    {r.note ? <p className="mt-1.5 text-sm text-slate-600 line-clamp-2">{r.note}</p> : null}
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <span
                      className={
                        r.status === "APPROVED"
                          ? "badge-approved"
                          : r.status === "REJECTED"
                          ? "badge-rejected"
                          : "badge-pending"
                      }
                    >
                      {r.status}
                    </span>
                    {r.status === "PENDING" ? (
                      <>
                        <button
                          onClick={() => approve(r.id)}
                          className="rounded-lg bg-brand-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-brand-700"
                        >
                          Accept
                        </button>
                        <button
                          onClick={() => reject(r.id)}
                          className="rounded-lg bg-rose-500 px-3 py-1.5 text-xs font-semibold text-white hover:bg-rose-600"
                        >
                          Reject
                        </button>
                      </>
                    ) : null}
                    <button
                      onClick={() => viewClient(r.clientId)}
                      className="rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      Profile
                    </button>
                  </div>
                </div>
              ))
            )}
          </div>
        </div>


      </section>

      {clientModal ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 p-4 backdrop-blur-sm">
          <div className="card w-full max-w-md p-6 shadow-2xl">
            <div className="mb-4 flex items-start justify-between">
              <div>
                <p className="text-xs font-bold uppercase tracking-[0.2em] text-partner-600">Client Profile</p>
                <h2 className="text-xl font-extrabold text-slate-900">{clientModal.name}</h2>
              </div>
              <button
                onClick={() => setClientModal(null)}
                className="rounded-full p-2 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="space-y-2 text-sm">
              <div className="rounded-xl bg-slate-50 p-3">
                <span className="text-slate-500">Email:</span> {clientModal.email}
              </div>
              <div className="rounded-xl bg-slate-50 p-3">
                <span className="text-slate-500">Status:</span>{" "}
                {clientModal.status ? "Active" : "Inactive"}
              </div>
              <div className="rounded-xl bg-slate-50 p-3">
                <span className="text-slate-500">Registered:</span>{" "}
                {clientModal.createdAt ? new Date(clientModal.createdAt).toLocaleDateString() : "-"}
              </div>
            </div>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
