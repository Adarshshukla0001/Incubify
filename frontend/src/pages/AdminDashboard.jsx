import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Building2, CheckCircle2, Clock3, Search, Users } from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";
import StatCard from "../components/StatCard";

export default function AdminDashboard() {
  const navigate = useNavigate();
  const [query, setQuery] = useState("");
  const [loading, setLoading] = useState(true);
  const [centers, setCenters] = useState([]);
  const [users, setUsers] = useState([]);
  const [profile, setProfile] = useState(null);
  const [error, setError] = useState("");

  const tokenExists = useMemo(() => Boolean(localStorage.getItem("token")), []);

  useEffect(() => {
    if (!tokenExists) {
      navigate("/admin/login");
      return;
    }
    loadDashboardData();
  }, [navigate, tokenExists]);

  const loadDashboardData = async () => {
    try {
      setLoading(true);
      setError("");
      const [centersRes, usersRes, profileRes] = await Promise.all([
        api.get("/api/centers"),
        api.get("/api/users"),
        api.get("/api/users/me"),
      ]);
      setCenters(centersRes.data || []);
      setUsers(usersRes.data || []);
      setProfile(profileRes.data);
    } catch (err) {
      setError(err.response?.data || "Unable to load dashboard data");
    } finally {
      setLoading(false);
    }
  };

  const totalClients = users.filter((u) => u.role === "CLIENT").length;
  const totalPartners = users.filter((u) => u.role === "PARTNER").length;
  const totalCenters = centers.length;
  const activeCenters = centers.filter(
    (c) => c.status === "APPROVED" && c.availabilityStatus === "AVAILABLE"
  ).length;

  const pendingCount = centers.filter((c) => c.status === "PENDING").length;
  const approvedCount = centers.filter((c) => c.status === "APPROVED").length;
  const rejectedCount = centers.filter((c) => c.status === "REJECTED").length;

  const stats = [
    { title: "Total Clients", value: totalClients, icon: Users, accent: "admin" },
    { title: "Total Partners", value: totalPartners, icon: Building2, accent: "partner" },
    { title: "Total Centers", value: totalCenters, icon: CheckCircle2, accent: "brand" },
    { title: "Active Centers", value: activeCenters, icon: Clock3, accent: "amber" },
  ];

  const recentCenters = centers
    .filter((r) => (r.name || "").toLowerCase().includes(query.toLowerCase()))
    .slice(0, 6);

  return (
    <DashboardLayout role="admin" adminActive="dashboard" user={profile}>
      <PageHeader
        theme="admin"
        eyebrow="Admin Panel"
        title="Platform Overview"
        description="Track clients, partners, and center lifecycle from one control panel."
        actions={
          <div className="card flex items-center gap-2 px-4 py-2.5">
            <Search size={18} className="text-slate-400" />
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search centers..."
              className="w-full bg-transparent text-sm outline-none md:w-52"
            />
          </div>
        }
      />

      <section className="mb-8 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {stats.map((s) => (
          <StatCard
            key={s.title}
            label={s.title}
            value={s.value}
            icon={s.icon}
            accent={s.accent}
            loading={loading}
          />
        ))}
      </section>

      {error ? <div className="alert-error mb-6">{error}</div> : null}

      <section className="grid gap-6 xl:grid-cols-3">
        <div className="card p-6 xl:col-span-2">
          <div className="mb-5 flex items-center justify-between">
            <h2 className="text-lg font-bold text-slate-900">Recent Centers</h2>
            <button
              onClick={() => navigate("/admin/centers")}
              className="text-sm font-semibold text-admin-600 hover:underline"
            >
              View All
            </button>
          </div>

          {loading ? (
            <p className="py-10 text-center text-slate-500">Loading centers...</p>
          ) : recentCenters.length === 0 ? (
            <p className="py-10 text-center text-slate-500">No centers found</p>
          ) : (
            <div className="space-y-2">
              {recentCenters.map((center) => (
                <div
                  key={center.id}
                  className="flex flex-col gap-2 rounded-xl border border-slate-100 bg-slate-50/50 p-4 md:flex-row md:items-center md:justify-between"
                >
                  <div>
                    <p className="font-semibold text-slate-900">{center.name}</p>
                    <p className="text-sm text-slate-500">{center.address || "No address"}</p>
                  </div>
                  <span
                    className={
                      center.status === "APPROVED"
                        ? "badge-approved"
                        : center.status === "REJECTED"
                        ? "badge-rejected"
                        : "badge-pending"
                    }
                  >
                    {center.status || "PENDING"}
                  </span>
                </div>
              ))}
            </div>
          )}
        </div>


      </section>
    </DashboardLayout>
  );
}
