import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Eye, FileText, Image, Search, Wifi, X } from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";

export default function AdminApprovals() {
  const navigate = useNavigate();
  const [centers, setCenters] = useState([]);
  const [loading, setLoading] = useState(true);
  const [query, setQuery] = useState("");
  const [error, setError] = useState("");
  const [actionLoading, setActionLoading] = useState(false);
  const [selectedCenter, setSelectedCenter] = useState(null);
  const [viewLoading, setViewLoading] = useState(false);
  const [user, setUser] = useState(null);

  const tokenExists = useMemo(() => Boolean(localStorage.getItem("token")), []);

  useEffect(() => {
    if (!tokenExists) {
      navigate("/admin/login");
      return;
    }
    loadData();
  }, [navigate, tokenExists]);

  const loadData = async () => {
    Promise.all([
      api.get("/api/centers/pending"),
      api.get("/api/users/me")
    ]).then(([centersRes, userRes]) => {
      setCenters(centersRes.data || []);
      setUser(userRes.data);
    }).catch(err => {
      setError(err.response?.data || "Unable to load pending approvals");
    }).finally(() => {
      setLoading(false);
    });
  };

  const handleApprove = async (centerId) => {
    try {
      setActionLoading(true);
      await api.put(`/api/centers/${centerId}/approve`);
      setCenters((current) => current.filter((c) => c.id !== centerId));
    } catch (err) {
      setError(err.response?.data || "Unable to approve center");
    } finally {
      setActionLoading(false);
    }
  };

  const handleReject = async (centerId) => {
    try {
      setActionLoading(true);
      await api.put(`/api/centers/${centerId}/reject`);
      setCenters((current) => current.filter((c) => c.id !== centerId));
    } catch (err) {
      setError(err.response?.data || "Unable to reject center");
    } finally {
      setActionLoading(false);
    }
  };

  const handleActionChange = (centerId, action) => {
    if (action === "APPROVE") {
      handleApprove(centerId);
      return;
    }
    if (action === "REJECT") {
      handleReject(centerId);
    }
  };

  const openCenterView = async (centerId) => {
    try {
      setViewLoading(true);
      setError("");
      const response = await api.get(`/api/centers/${centerId}`);
      setSelectedCenter(response.data || null);
    } catch (err) {
      setError(err.response?.data || "Unable to load center details");
    } finally {
      setViewLoading(false);
    }
  };

  const visible = centers.filter((c) => {
    const q = query.toLowerCase();
    return (
      (c.name || "").toLowerCase().includes(q) ||
      (c.address || "").toLowerCase().includes(q) ||
      (c.ownerEmail || "").toLowerCase().includes(q)
    );
  });

  return (
    <DashboardLayout role="admin" adminActive="approvals" user={user}>
        <PageHeader
          theme="admin"
          eyebrow="Admin Panel"
          title="Approvals"
          description="Approve or reject pending centers."
        />

        {error ? <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700 mb-4">{error}</div> : null}

        <div className="bg-white rounded-2xl shadow-sm overflow-hidden border border-slate-200">
          <div className="p-4 border-b border-slate-200">
            <div className="bg-slate-50 rounded-xl px-4 py-3 flex items-center gap-2 w-full md:w-auto">
              <Search size={18} className="text-slate-400" />
              <input 
                value={query} onChange={(e) => setQuery(e.target.value)} 
                placeholder="Search pending..." 
                className="outline-none bg-transparent w-full"
              />
            </div>
          </div>
          {loading ? (
            <div className="p-8 text-center text-slate-500">Loading approvals...</div>
          ) : visible.length === 0 ? (
            <div className="p-8 text-center text-slate-500">No pending centers</div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead className="bg-slate-50 text-slate-600">
                  <tr>
                    <th className="text-left px-4 py-3">Name</th>
                    <th className="text-left px-4 py-3">Address</th>
                    <th className="text-left px-4 py-3">Owner Email</th>
                    <th className="text-left px-4 py-3">Status</th>
                    <th className="text-left px-4 py-3">View</th>
                    <th className="text-left px-4 py-3">Action</th>
                  </tr>
                </thead>
                <tbody>
                  {visible.map((center) => (
                    <tr key={center.id} className="border-t border-slate-100">
                      <td className="px-4 py-3 font-medium text-slate-900">{center.name || "-"}</td>
                      <td className="px-4 py-3 text-slate-700">{center.address || "No address"}</td>
                      <td className="px-4 py-3 text-slate-700">{center.ownerEmail || "-"}</td>
                      <td className="px-4 py-3">
                        <span className="px-2 py-1 rounded-full text-xs font-semibold bg-amber-100 text-amber-700">PENDING</span>
                      </td>
                      <td className="px-4 py-3">
                        <button onClick={() => openCenterView(center.id)} className="px-3 py-1 rounded-lg bg-cyan-50 text-cyan-700 text-xs font-semibold inline-flex items-center gap-1">
                          <Eye className="h-3 w-3" /> View
                        </button>
                      </td>
                      <td className="px-4 py-3">
                        <select
                          defaultValue=""
                          onChange={(e) => {
                            handleActionChange(center.id, e.target.value);
                            e.target.value = "";
                          }}
                          disabled={actionLoading}
                          className="rounded-lg border border-slate-300 bg-white px-2 py-1 text-xs font-semibold disabled:opacity-50"
                        >
                          <option value="" disabled>Select</option>
                          <option value="APPROVE">Approve</option>
                          <option value="REJECT">Reject</option>
                        </select>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

      {selectedCenter ? (
        <div className="fixed inset-0 z-50 bg-slate-950/70 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="w-full max-w-4xl max-h-[90vh] overflow-y-auto rounded-3xl bg-white shadow-2xl border border-slate-200">
            <div className="px-5 py-4 border-b border-slate-200 flex items-center justify-between">
              <h2 className="text-2xl font-bold text-slate-900">{selectedCenter.name}</h2>
              <button onClick={() => setSelectedCenter(null)} className="rounded-full p-2 hover:bg-slate-100 text-slate-500">
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="p-6 space-y-6">
              {viewLoading ? (
                <div className="rounded-2xl border border-slate-200 bg-slate-50 p-8 text-center text-slate-500">Loading center details...</div>
              ) : null}

              <div className="overflow-hidden rounded-2xl bg-slate-100 aspect-[16/9] border border-slate-200">
                {selectedCenter.mainImage ? (
                  <img src={selectedCenter.mainImage} alt={selectedCenter.name} className="h-full w-full object-cover" loading="lazy" />
                ) : (
                  <div className="flex h-full items-center justify-center text-slate-400 text-lg">No image available</div>
                )}
              </div>

              <div>
                <h3 className="text-sm font-semibold uppercase tracking-wide text-slate-500 mb-2">Description</h3>
                <p className="text-slate-700">{selectedCenter.description || "No description added."}</p>
              </div>

              <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
                <div className="rounded-lg bg-slate-50 p-4">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Monthly Price</p>
                  <p className="text-2xl font-bold text-slate-900 mt-2">{selectedCenter.monthlyPrice ?? "-"}</p>
                </div>
                <div className="rounded-lg bg-slate-50 p-4">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Yearly Price</p>
                  <p className="text-2xl font-bold text-slate-900 mt-2">{selectedCenter.yearlyPrice ?? "-"}</p>
                </div>
                <div className="rounded-lg bg-slate-50 p-4">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Area</p>
                  <p className="text-2xl font-bold text-slate-900 mt-2">{selectedCenter.areaSquareFeet ?? "-"} sq ft</p>
                </div>
                <div className="rounded-lg bg-slate-50 p-4">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Seating</p>
                  <p className="text-2xl font-bold text-slate-900 mt-2">{selectedCenter.seatingCapacity ?? "-"}</p>
                </div>
              </div>

              <div className="grid grid-cols-2 md:grid-cols-3 gap-4">
                <div className="rounded-lg bg-cyan-50 p-4 border border-cyan-200">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Status</p>
                  <p className={`text-lg font-bold mt-2 ${selectedCenter.status === "APPROVED" ? "text-emerald-600" : selectedCenter.status === "REJECTED" ? "text-red-600" : "text-amber-600"}`}>
                    {selectedCenter.status || "PENDING"}
                  </p>
                </div>
                <div className="rounded-lg bg-slate-50 p-4">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Availability</p>
                  <p className={`text-lg font-bold mt-2 ${selectedCenter.availabilityStatus === "OCCUPIED" ? "text-slate-600" : "text-cyan-600"}`}>
                    {selectedCenter.availabilityStatus || "AVAILABLE"}
                  </p>
                </div>
                <div className="rounded-lg bg-slate-50 p-4">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Rating</p>
                  <p className="text-lg font-bold text-slate-900 mt-2">{selectedCenter.rating ?? 0}</p>
                </div>
              </div>

              <div className="border-t border-slate-200 pt-6">
                <h3 className="text-lg font-semibold text-slate-900 mb-3">Location</h3>
                <p className="font-semibold text-slate-900">{selectedCenter.address || "-"}</p>
                <p className="text-xs text-slate-500 mt-1">Lat: {selectedCenter.latitude ?? "-"} · Lng: {selectedCenter.longitude ?? "-"}</p>
              </div>

              <div className="border-t border-slate-200 pt-6">
                <h3 className="text-lg font-semibold text-slate-900 mb-3">Owner Info</h3>
                <p className="font-semibold text-slate-900">{selectedCenter.ownerName || "-"}</p>
                <p className="text-xs text-slate-500">{selectedCenter.ownerEmail || "-"}</p>
                <p className="text-xs text-slate-500">{selectedCenter.ownerPhone || "-"}</p>
              </div>

              <div className="border-t border-slate-200 pt-6">
                <h3 className="text-lg font-semibold text-slate-900 mb-3">Facilities</h3>
                <div className="flex flex-wrap gap-2">
                  {selectedCenter.internetWifi ? <span className="inline-flex items-center gap-2 rounded-full bg-cyan-50 border border-cyan-200 px-3 py-1 text-sm text-cyan-700"><Wifi className="h-4 w-4" />WiFi</span> : null}
                  {selectedCenter.meetingRooms ? <span className="inline-flex items-center gap-2 rounded-full bg-blue-50 border border-blue-200 px-3 py-1 text-sm text-blue-700">Meeting Rooms</span> : null}
                  {selectedCenter.labsInfrastructure ? <span className="inline-flex items-center gap-2 rounded-full bg-purple-50 border border-purple-200 px-3 py-1 text-sm text-purple-700">Labs & Infrastructure</span> : null}
                  {!selectedCenter.internetWifi && !selectedCenter.meetingRooms && !selectedCenter.labsInfrastructure ? <p className="text-slate-500">No facilities listed</p> : null}
                </div>
              </div>

              {(selectedCenter.images || []).length > 0 ? (
                <div className="border-t border-slate-200 pt-6">
                  <h3 className="text-lg font-semibold text-slate-900 mb-3">Gallery</h3>
                  <div className="flex flex-wrap gap-2">
                    {selectedCenter.images.map((imageLink, index) => (
                      <a key={`${selectedCenter.id}-gallery-${index}`} href={imageLink} target="_blank" rel="noreferrer" className="inline-flex items-center gap-2 rounded-full border border-cyan-200 bg-cyan-50 px-3 py-2 text-sm font-medium text-cyan-700 hover:bg-cyan-100">
                        <Image className="h-4 w-4" /> View {index + 1}
                      </a>
                    ))}
                  </div>
                </div>
              ) : null}

              {(selectedCenter.verificationDocuments || []).length > 0 ? (
                <div className="border-t border-slate-200 pt-6">
                  <h3 className="text-lg font-semibold text-slate-900 mb-3">Documents</h3>
                  <div className="flex flex-wrap gap-2">
                    {selectedCenter.verificationDocuments.map((doc, index) => (
                    <a key={`${selectedCenter.id}-doc-${index}`} href={doc} target="_blank" rel="noreferrer" className="inline-flex items-center gap-2 rounded-full border border-amber-200 bg-amber-50 px-3 py-2 text-sm font-medium text-amber-700 hover:bg-amber-100">
                      <FileText className="h-4 w-4" /> Doc {index + 1}
                    </a>
                  ))}
                  </div>
                </div>
              ) : null}
            </div>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
