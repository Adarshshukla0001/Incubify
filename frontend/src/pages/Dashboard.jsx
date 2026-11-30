import { useEffect, useMemo, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import {
  ArrowRight,
  Building2,
  Eye,
  Loader2,
  MapPin,
  Search,
  Send,
  SlidersHorizontal,
  X,
} from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";
import StatCard from "../components/StatCard";
import CenterDetailsModal from "../components/CenterDetailsModal";
import { getId } from "../utils";

const requestStatusColors = {
  PENDING: "bg-amber-100 text-amber-700",
  APPROVED: "bg-emerald-100 text-emerald-700",
  REJECTED: "bg-rose-100 text-rose-700",
  CANCELLED: "bg-slate-100 text-slate-700",
};

function formatMoney(value) {
  if (value === null || value === undefined || value === "") {
    return "-";
  }

  return `₹${Number(value).toLocaleString("en-IN")}`;
}

const initialFormData = {
  startupName: "",
  industry: "",
  startupDescription: "",
  teamSize: "",
  seatsRequired: "",
  duration: "",
  preferredJoiningDate: "",
  additionalRequirements: "",
  declaration: false,
};

function Dashboard() {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const [loading, setLoading] = useState(true);
  const [savingRequest, setSavingRequest] = useState(false);
  const [search, setSearch] = useState("");
  const [error, setError] = useState("");
  const [centers, setCenters] = useState([]);
  const [requests, setRequests] = useState([]);
  const [profile, setProfile] = useState(null);
  const [activeCenter, setActiveCenter] = useState(null);
  const [showApplicationForm, setShowApplicationForm] = useState(false);
  const [formData, setFormData] = useState(initialFormData);
  const [formErrors, setFormErrors] = useState({});

  const industries = ["AI", "EdTech", "FinTech", "HealthTech", "E-Commerce", "Manufacturing", "Other"];
  const durations = ["Monthly", "Quarterly", "Yearly"];

  const tokenExists = useMemo(() => {
    const token = localStorage.getItem("token");
    return Boolean(token && token !== "null" && token !== "undefined");
  }, []);

  useEffect(() => {
    if (!tokenExists) {
      localStorage.removeItem("token");
      navigate("/login");
      return;
    }

    loadDashboard();
  }, [navigate, tokenExists]);

  // /dashboard?apply=<centerId> (from the search page) opens the application form for that center
  useEffect(() => {
    const applyId = searchParams.get("apply");
    if (!applyId || centers.length === 0) return;
    const target = centers.find((c) => getId(c) === applyId);
    if (target) {
      setActiveCenter(target);
      setShowApplicationForm(true);
    }
    setSearchParams({}, { replace: true });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [centers]);

  const loadDashboard = async () => {
    try {
      setLoading(true);
      setError("");
      const [centersResponse, requestsResponse, profileResponse] = await Promise.all([
        api.get("/api/centers/approved"),
        api.get("/api/requests/me"),
        api.get("/api/users/me"),
      ]);

      const profileData = profileResponse.data || null;
      if (profileData?.role && profileData.role !== "CLIENT") {
        localStorage.removeItem("token");
        localStorage.removeItem("partnerToken");
        navigate("/login");
        return;
      }

      setCenters((centersResponse.data || []).map(center => ({ ...center, id: getId(center) })));
      setRequests((requestsResponse.data || []).map(req => ({ ...req, id: getId(req), centerId: req.centerId ? getId({ id: req.centerId, _id: req.centerId }) : null })));
      setProfile(profileData);
    } catch (err) {
      if (err.response?.status === 400 || err.response?.status === 401 || err.response?.status === 403) {
        localStorage.removeItem("token");
        navigate("/login");
        return;
      }
      setError(err.response?.data || "Unable to load dashboard");
    } finally {
      setLoading(false);
    }
  };

  const logout = () => {
    localStorage.removeItem("token");
    localStorage.removeItem("partnerToken");
    navigate("/login");
  };

  const filteredCenters = centers.filter((center) => {
    const query = search.toLowerCase();
    return (
      (center.name || "").toLowerCase().includes(query) ||
      (center.address || "").toLowerCase().includes(query) ||
      (center.ownerName || "").toLowerCase().includes(query) ||
      (center.ownerEmail || "").toLowerCase().includes(query) ||
      (center.description || "").toLowerCase().includes(query)
    );
  });

  const stats = [
    { label: "Live Centers", value: centers.length },
    { label: "My Requests", value: requests.length },
    { label: "Pending", value: requests.filter((request) => request.status === "PENDING").length },
    { label: "Profile", value: profile?.status ? "Active" : "Edit" },
  ];

  const validateForm = () => {
    const errors = {};
    if (!formData.startupName.trim()) errors.startupName = "Startup name is required";
    if (!formData.industry) errors.industry = "Industry is required";
    if (!formData.startupDescription.trim()) errors.startupDescription = "Startup description is required";
    if (formData.startupDescription.length > 300) errors.startupDescription = "Description cannot exceed 300 characters";
    if (!formData.teamSize || formData.teamSize < 1) errors.teamSize = "Team size must be at least 1";
    if (!formData.seatsRequired || formData.seatsRequired < 1) errors.seatsRequired = "Seats required must be at least 1";
    if (!formData.duration) errors.duration = "Duration is required";
    if (!formData.preferredJoiningDate) errors.preferredJoiningDate = "Preferred joining date is required";
    if (!formData.declaration) errors.declaration = "You must confirm the declaration";
    return errors;
  };

  const handleRequestCenter = async (event) => {
    event.preventDefault();
    const errors = validateForm();
    if (Object.keys(errors).length > 0) {
      setFormErrors(errors);
      return;
    }

    if (!activeCenter) {
      return;
    }

    if (profile?.role && profile.role !== "CLIENT") {
      localStorage.removeItem("token");
      localStorage.removeItem("partnerToken");
      navigate("/login");
      return;
    }

    try {
      setSavingRequest(true);
      setError("");
      await api.post(`/api/requests/center/${activeCenter.id}`, {
        startupName: formData.startupName,
        industry: formData.industry,
        startupDescription: formData.startupDescription,
        teamSize: Number(formData.teamSize),
        seatsRequired: Number(formData.seatsRequired),
        duration: formData.duration,
        preferredJoiningDate: formData.preferredJoiningDate,
        additionalRequirements: formData.additionalRequirements,
      });
      setFormData(initialFormData);
      setFormErrors({});
      setShowApplicationForm(false);
      setActiveCenter(null);
      await loadDashboard();
    } catch (err) {
      setError(err.response?.data || "Unable to submit request");
    } finally {
      setSavingRequest(false);
    }
  };

  return (
    <DashboardLayout role="client" user={profile}>
        <PageHeader
          theme="client"
          eyebrow="Client Portal"
          title="Discover Centers"
          description="Browse verified incubation spaces, submit requests, and track your journey."
          actions={
            <>
              <button onClick={loadDashboard} className="btn-secondary px-4 py-2">
                <SlidersHorizontal size={18} /> Refresh
              </button>
              <button onClick={() => navigate("/client/requests")} className="btn-primary px-4 py-2">
                My Requests
              </button>
            </>
          }
        />

        {error ? <div className="alert-error mb-4">{error}</div> : null}

        <section className="mb-8 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {stats.map((item) => (
            <StatCard key={item.label} label={item.label} value={item.value} loading={loading} accent="brand" />
          ))}
        </section>

        <section className="grid xl:grid-cols-3 gap-6">
          <div className="xl:col-span-2 card p-6">
            <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between mb-5">
              <div>
                <h2 className="text-xl font-bold">Search Centers</h2>
                <p className="text-sm text-slate-500">Filter by name, address, owner, or description.</p>
              </div>
              <div className="flex w-full flex-col gap-3 sm:flex-row lg:w-auto lg:min-w-[28rem]">
                <div className="flex flex-1 items-center gap-2 rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 focus-within:border-brand-400 focus-within:ring-2 focus-within:ring-brand-500/20 transition-all">
                  <Search className="h-4 w-4 text-slate-500 shrink-0" />
                  <input value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Search centers..." className="w-full bg-transparent outline-none placeholder:text-slate-400 text-sm" />
                </div>
              </div>
            </div>

            <div className="grid gap-5 md:grid-cols-2 xl:grid-cols-2">
              {loading ? (
                <div className="md:col-span-2 rounded-3xl border border-slate-200 bg-slate-50 p-8 text-center text-slate-500">
                  <Loader2 className="mx-auto mb-3 h-5 w-5 animate-spin text-brand-600" />
                  Loading live centers...
                </div>
              ) : filteredCenters.length === 0 ? (
                <div className="md:col-span-2 rounded-3xl border border-slate-200 bg-slate-50 p-8 text-center">
                  <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-full bg-slate-100">
                    <Search className="h-5 w-5 text-slate-400" />
                  </div>
                  <p className="font-medium text-slate-900">No centers found</p>
                  <p className="mt-1 text-sm text-slate-500">Try adjusting your search criteria</p>
                </div>
              ) : (
                filteredCenters.map((center) => {
                  const alreadyRequested = requests.some((request) => request.centerId === center.id && (request.status === "PENDING" || request.status === "APPROVED"));

                    return (
                      <article key={center.id} className="card-hover group overflow-hidden bg-white">
                        <div className="h-44 bg-slate-100 relative">
                          {center.mainImage ? (
                          <img src={center.mainImage} alt={center.name} className="h-full w-full object-cover transition group-hover:scale-105 duration-500" loading="lazy" />
                        ) : (
                            <div className="flex h-full items-center justify-center bg-gradient-to-br from-emerald-100 via-cyan-50 to-slate-100 text-slate-400">
                              <Building2 className="h-12 w-12" />
                            </div>
                          )}
                          {center.seatingCapacity ? (
                            <span className="absolute top-3 right-3 rounded-full bg-white/90 backdrop-blur-sm px-3 py-1 text-xs font-bold text-slate-700 shadow-sm">
                              {center.seatingCapacity} seats
                            </span>
                          ) : null}
                        </div>

                        <div className="p-5">
                          <div>
                            <h3 className="text-lg font-bold text-slate-900 group-hover:text-brand-700 transition-colors">{center.name || "Unnamed center"}</h3>
                            <p className="mt-1 flex items-center gap-1 text-xs text-slate-500">
                              <MapPin className="h-3 w-3 shrink-0" />
                              {center.address || "No address"}
                            </p>
                          </div>

                          <p className="mt-3 line-clamp-2 text-sm text-slate-600 leading-relaxed">{center.description || "Complete center details are available in the view modal."}</p>

                          <div className="mt-4 grid grid-cols-2 gap-3">
                            <div className="rounded-xl bg-slate-50 p-3 border border-slate-100">
                              <p className="text-xs text-slate-500 mb-1">Monthly</p>
                              <p className="text-sm font-bold text-slate-900">{formatMoney(center.monthlyPrice)}</p>
                            </div>
                            <div className="rounded-xl bg-slate-50 p-3 border border-slate-100">
                              <p className="text-xs text-slate-500 mb-1">Yearly</p>
                              <p className="text-sm font-bold text-slate-900">{formatMoney(center.yearlyPrice)}</p>
                            </div>
                          </div>

                          <div className="mt-4 flex flex-wrap gap-2">
                            {center.internetWiFi ? <span className="rounded-full bg-cyan-50 px-3 py-1 text-xs font-semibold text-cyan-700 border border-cyan-100">WiFi</span> : null}
                            {center.meetingRooms ? <span className="rounded-full bg-cyan-50 px-3 py-1 text-xs font-semibold text-cyan-700 border border-cyan-100">Meeting Rooms</span> : null}
                            {center.labsInfrastructure ? <span className="rounded-full bg-cyan-50 px-3 py-1 text-xs font-semibold text-cyan-700 border border-cyan-100">Labs</span> : null}
                            {!center.internetWiFi && !center.meetingRooms && !center.labsInfrastructure ? (
                              <span className="text-xs text-slate-400">No facilities listed</span>
                            ) : null}
                          </div>

                          <div className="mt-5 grid grid-cols-2 gap-3">
                            <button onClick={() => setActiveCenter(center)} className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 hover:border-brand-300 hover:text-brand-700 transition-all">
                              <Eye className="h-4 w-4" /> View
                            </button>
                            <button
                              onClick={() => {
                                setActiveCenter(center);
                                setFormData(initialFormData);
                                setFormErrors({});
                                setShowApplicationForm(true);
                              }}
                              disabled={alreadyRequested}
                              className="inline-flex items-center justify-center gap-2 rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-brand-700 disabled:cursor-not-allowed disabled:bg-slate-300 disabled:text-slate-500 transition-all shadow-sm hover:shadow-md"
                            >
                              <Send className="h-4 w-4" /> {alreadyRequested ? "Requested" : "Request"}
                            </button>
                          </div>
                        </div>
                      </article>
                    );
                })
              )}
            </div>
          </div>
        </section>

      {/* Center Details Modal (for View button) */}
      {activeCenter && !showApplicationForm ? (
        <CenterDetailsModal center={activeCenter} onClose={() => setActiveCenter(null)} />
      ) : null}

      {/* Application Form Modal (for Request button) */}
      {activeCenter && showApplicationForm ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 p-4 backdrop-blur-sm">
          <div className="w-full max-w-3xl max-h-[90vh] overflow-y-auto rounded-3xl bg-white shadow-2xl border border-slate-200 animate-scale-in">
            <div className="sticky top-0 flex items-center justify-between border-b border-slate-200 bg-white px-6 py-4">
              <div>
                <p className="text-xs font-semibold uppercase tracking-[0.2em] text-emerald-600">Application form</p>
                <h2 className="text-2xl font-black text-slate-900">Apply for {activeCenter.name}</h2>
              </div>
              <button onClick={() => { setShowApplicationForm(false); setActiveCenter(null); setFormData(initialFormData); setFormErrors({}); }} className="rounded-full p-2 text-slate-500 hover:bg-slate-100 transition">
                <X className="h-6 w-6" />
              </button>
            </div>

            <form onSubmit={handleRequestCenter} className="p-6 space-y-6">
              {/* Startup Information */}
              <div>
                <h3 className="text-lg font-bold text-slate-900 mb-4">Startup Information</h3>
                <div className="grid gap-4 sm:grid-cols-2">
                  <div className="sm:col-span-2">
                    <label className="block text-sm font-medium text-slate-700 mb-1">Startup / Company Name *</label>
                    <input
                      type="text"
                      name="startupName"
                      value={formData.startupName}
                      onChange={(e) => setFormData({...formData, startupName: e.target.value})}
                      className={`w-full rounded-xl border px-4 py-3 text-sm outline-none transition-all focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 ${formErrors.startupName ? 'border-rose-500' : 'border-slate-300'}`}
                      placeholder="Enter your startup name"
                    />
                    {formErrors.startupName && <p className="text-xs text-rose-600 mt-1">{formErrors.startupName}</p>}
                  </div>
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Industry *</label>
                    <select
                      name="industry"
                      value={formData.industry}
                      onChange={(e) => setFormData({...formData, industry: e.target.value})}
                      className={`w-full rounded-xl border px-4 py-3 text-sm outline-none transition-all focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 ${formErrors.industry ? 'border-rose-500' : 'border-slate-300'}`}
                    >
                      <option value="">Select industry</option>
                      {industries.map(ind => (
                        <option key={ind} value={ind}>{ind}</option>
                      ))}
                    </select>
                    {formErrors.industry && <p className="text-xs text-rose-600 mt-1">{formErrors.industry}</p>}
                  </div>
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Team Size *</label>
                    <input
                      type="number"
                      name="teamSize"
                      min="1"
                      value={formData.teamSize}
                      onChange={(e) => setFormData({...formData, teamSize: e.target.value})}
                      className={`w-full rounded-xl border px-4 py-3 text-sm outline-none transition-all focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 ${formErrors.teamSize ? 'border-rose-500' : 'border-slate-300'}`}
                      placeholder="Number of team members"
                    />
                    {formErrors.teamSize && <p className="text-xs text-rose-600 mt-1">{formErrors.teamSize}</p>}
                  </div>
                  <div className="sm:col-span-2">
                    <label className="block text-sm font-medium text-slate-700 mb-1">Startup Description * (Max 300 characters)</label>
                    <textarea
                      name="startupDescription"
                      value={formData.startupDescription}
                      onChange={(e) => setFormData({...formData, startupDescription: e.target.value})}
                      maxLength={300}
                      rows={3}
                      className={`w-full rounded-xl border px-4 py-3 text-sm outline-none transition-all focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 ${formErrors.startupDescription ? 'border-rose-500' : 'border-slate-300'}`}
                      placeholder="Tell us about your startup..."
                    />
                    <div className="flex justify-between items-center mt-1">
                      {formErrors.startupDescription && <p className="text-xs text-rose-600">{formErrors.startupDescription}</p>}
                      <p className="text-xs text-slate-500">{formData.startupDescription.length}/300</p>
                    </div>
                  </div>
                </div>
              </div>

              {/* Incubation Requirements */}
              <div>
                <h3 className="text-lg font-bold text-slate-900 mb-4">Incubation Requirements</h3>
                <div className="grid gap-4 sm:grid-cols-2">
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Seats Required *</label>
                    <input
                      type="number"
                      name="seatsRequired"
                      min="1"
                      value={formData.seatsRequired}
                      onChange={(e) => setFormData({...formData, seatsRequired: e.target.value})}
                      className={`w-full rounded-xl border px-4 py-3 text-sm outline-none transition-all focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 ${formErrors.seatsRequired ? 'border-rose-500' : 'border-slate-300'}`}
                      placeholder="Number of seats needed"
                    />
                    {formErrors.seatsRequired && <p className="text-xs text-rose-600 mt-1">{formErrors.seatsRequired}</p>}
                  </div>
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Duration *</label>
                    <select
                      name="duration"
                      value={formData.duration}
                      onChange={(e) => setFormData({...formData, duration: e.target.value})}
                      className={`w-full rounded-xl border px-4 py-3 text-sm outline-none transition-all focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 ${formErrors.duration ? 'border-rose-500' : 'border-slate-300'}`}
                    >
                      <option value="">Select duration</option>
                      {durations.map(dur => (
                        <option key={dur} value={dur}>{dur}</option>
                      ))}
                    </select>
                    {formErrors.duration && <p className="text-xs text-rose-600 mt-1">{formErrors.duration}</p>}
                  </div>
                  <div className="sm:col-span-2">
                    <label className="block text-sm font-medium text-slate-700 mb-1">Preferred Joining Date *</label>
                    <input
                      type="date"
                      name="preferredJoiningDate"
                      value={formData.preferredJoiningDate}
                      onChange={(e) => setFormData({...formData, preferredJoiningDate: e.target.value})}
                      min={new Date().toISOString().split('T')[0]}
                      className={`w-full rounded-xl border px-4 py-3 text-sm outline-none transition-all focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 ${formErrors.preferredJoiningDate ? 'border-rose-500' : 'border-slate-300'}`}
                    />
                    {formErrors.preferredJoiningDate && <p className="text-xs text-rose-600 mt-1">{formErrors.preferredJoiningDate}</p>}
                  </div>
                  <div className="sm:col-span-2">
                    <label className="block text-sm font-medium text-slate-700 mb-1">Additional Requirements (Optional)</label>
                    <textarea
                      name="additionalRequirements"
                      value={formData.additionalRequirements}
                      onChange={(e) => setFormData({...formData, additionalRequirements: e.target.value})}
                      rows={3}
                      className="w-full rounded-xl border border-slate-300 px-4 py-3 text-sm outline-none transition-all focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20"
                      placeholder="Any specific requirements..."
                    />
                  </div>
                </div>
              </div>

              {/* Declaration */}
              <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                <label className="flex items-start gap-3 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={formData.declaration}
                    onChange={(e) => setFormData({...formData, declaration: e.target.checked})}
                    className="h-5 w-5 rounded border-slate-300 text-emerald-600 focus:ring-emerald-500 mt-0.5"
                  />
                  <span className="text-sm text-slate-700">
                    I confirm that all information provided is correct.
                  </span>
                </label>
                {formErrors.declaration && <p className="text-xs text-rose-600 mt-2 pl-8">{formErrors.declaration}</p>}
              </div>

              {/* Buttons */}
              <div className="flex flex-col sm:flex-row gap-3 pt-2">
                <button
                  type="button"
                  onClick={() => { setShowApplicationForm(false); setActiveCenter(null); setFormData(initialFormData); setFormErrors({}); }}
                  className="flex-1 px-5 py-3 rounded-2xl border border-slate-300 text-slate-700 hover:bg-slate-50 font-medium transition-all"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={savingRequest}
                  className="flex-1 inline-flex items-center justify-center gap-2 rounded-2xl bg-brand-600 px-5 py-3 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60 transition-all shadow-sm hover:shadow-md"
                >
                  <Send className="h-4 w-4" />
                  {savingRequest ? "Submitting..." : "Submit Request"}
                </button>
              </div>
            </form>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}

export default Dashboard;