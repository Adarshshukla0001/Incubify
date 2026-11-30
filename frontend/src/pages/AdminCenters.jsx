import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Edit2, FileText, Image, Search, Wifi, X, Eye } from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";
import CenterDetailsModal from "../components/CenterDetailsModal";
import { getId } from "../utils";

const emptyEditCenter = {
  id: "",
  name: "",
  description: "",
  address: "",
  ownerName: "",
  ownerEmail: "",
  ownerPhone: "",
  monthlyPrice: "",
  yearlyPrice: "",
  seatingCapacity: "",
  areaSquareFeet: "",
  status: "PENDING",
  availabilityStatus: "AVAILABLE",
};

export default function AdminCenters() {
  const navigate = useNavigate();
  const [centers, setCenters] = useState([]);
  const [loading, setLoading] = useState(true);
  const [query, setQuery] = useState("");
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);
  const [showEdit, setShowEdit] = useState(false);
  const [editCenter, setEditCenter] = useState(emptyEditCenter);
  const [selectedCenterDetails, setSelectedCenterDetails] = useState(null);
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
    try {
      setLoading(true);
      setError("");
      const [centersRes, userRes] = await Promise.all([
        api.get("/api/centers"),
        api.get("/api/users/me")
      ]);
      setCenters((centersRes.data || []).map(center => ({ ...center, id: getId(center) })));
      setUser(userRes.data);
    } catch (err) {
      setError(err.response?.data || "Unable to load centers");
    } finally {
      setLoading(false);
    }
  };

  const openEdit = (center) => {
    setEditCenter({
      id: center.id,
      name: center.name || "",
      description: center.description || "",
      address: center.address || "",
      ownerName: center.ownerName || "",
      ownerEmail: center.ownerEmail || "",
      ownerPhone: center.ownerPhone || "",
      monthlyPrice: center.monthlyPrice ?? "",
      yearlyPrice: center.yearlyPrice ?? "",
      seatingCapacity: center.seatingCapacity ?? "",
      areaSquareFeet: center.areaSquareFeet ?? "",
      status: center.status || "PENDING",
      availabilityStatus: center.availabilityStatus || "OCCUPIED",
    });
    setShowEdit(true);
  };

  const saveCenter = async (event) => {
    event.preventDefault();
    try {
      setSaving(true);
      const payload = {
        name: editCenter.name,
        description: editCenter.description,
        address: editCenter.address,
        ownerName: editCenter.ownerName,
        ownerEmail: editCenter.ownerEmail,
        ownerPhone: editCenter.ownerPhone,
        monthlyPrice: editCenter.monthlyPrice === "" ? null : Number(editCenter.monthlyPrice),
        yearlyPrice: editCenter.yearlyPrice === "" ? null : Number(editCenter.yearlyPrice),
        seatingCapacity: editCenter.seatingCapacity === "" ? null : Number(editCenter.seatingCapacity),
        areaSquareFeet: editCenter.areaSquareFeet === "" ? null : Number(editCenter.areaSquareFeet),
        status: editCenter.status,
        availabilityStatus: editCenter.availabilityStatus,
      };
      const response = await api.put(`/api/centers/${editCenter.id}/admin`, payload);
      const updated = { ...response.data, id: getId(response.data) };
      setCenters((current) => current.map((c) => (c.id === updated.id ? updated : c)));
      if (selectedCenterDetails?.id === updated.id) {
        setSelectedCenterDetails(updated);
      }
      setShowEdit(false);
      setEditCenter(emptyEditCenter);
    } catch (err) {
      setError(err.response?.data || "Unable to update center");
    } finally {
      setSaving(false);
    }
  };

  const updateStatus = async (center, nextStatus) => {
    try {
      console.log("Updating center", center.id, "to status", nextStatus);
      const response = await api.put(`/api/centers/${center.id}/status/${nextStatus}`);
      console.log("Backend response:", response.data);
      const updated = { ...response.data, id: getId(response.data) };
      setCenters((current) => current.map((c) => (c.id === updated.id ? updated : c)));
      if (selectedCenterDetails?.id === updated.id) {
        setSelectedCenterDetails(updated);
      }
    } catch (err) {
      console.error("Status update error:", err);
      setError(err.response?.data || "Unable to update center status");
    }
  };

  const updateAvailability = async (center, nextStatus) => {
    try {
      const response = await api.put(`/api/centers/${center.id}/availability/${nextStatus}`);
      const updated = { ...response.data, id: getId(response.data) };
      setCenters((current) => current.map((c) => (c.id === updated.id ? updated : c)));
      if (selectedCenterDetails?.id === updated.id) {
        setSelectedCenterDetails(updated);
      }
    } catch (err) {
      setError(err.response?.data || "Unable to update availability");
    }
  };

  const visibleCenters = centers.filter((c) => {
    const q = query.toLowerCase();
    return (
      (c.name || "").toLowerCase().includes(q) ||
      (c.address || "").toLowerCase().includes(q) ||
      (c.ownerEmail || "").toLowerCase().includes(q)
    );
  });

  return (
    <DashboardLayout role="admin" adminActive="centers" user={user}>
        <PageHeader
          theme="admin"
          eyebrow="Admin Panel"
          title="Centers"
          description="View complete center details and control status/availability."
        />

        {error ? <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700 mb-4">{error}</div> : null}

        <div className="bg-white rounded-2xl shadow-sm overflow-hidden border border-slate-200">
          <div className="p-4 border-b border-slate-200">
            <div className="bg-slate-50 rounded-xl px-4 py-3 flex items-center gap-2 w-full md:w-auto">
              <Search size={18} className="text-slate-400" />
              <input 
                value={query} 
                onChange={(e) => setQuery(e.target.value)} 
                placeholder="Search centers..." 
                className="outline-none bg-transparent w-full"
              />
            </div>
          </div>
          <div className="overflow-x-auto">
            <table className="min-w-full text-sm">
              <thead className="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-600">
                <tr>
                  <th className="px-4 py-3">Name</th>
                  <th className="px-4 py-3">Owner ID</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Availability</th>
                  <th className="px-4 py-3">View</th>
                  <th className="px-4 py-3">Edit</th>
                </tr>
              </thead>

              <tbody>
                {loading ? (
                  <tr>
                    <td colSpan={6} className="px-4 py-8 text-center text-slate-500">Loading centers...</td>
                  </tr>
                ) : visibleCenters.length === 0 ? (
                  <tr>
                    <td colSpan={6} className="px-4 py-8 text-center text-slate-500">No centers found</td>
                  </tr>
                ) : (
                  visibleCenters.map((center) => (
                    <tr key={center.id} className="border-t border-slate-100 hover:bg-slate-50/80">
                      <td className="px-4 py-3 font-semibold text-slate-900">{center.name || "-"}</td>
                      <td className="px-4 py-3 text-slate-600">{center.ownerId || center.ownerEmail || "-"}</td>
                      <td className="px-4 py-3">
                        <select
                          value={center.status || "PENDING"}
                          onChange={(e) => updateStatus(center, e.target.value)}
                          className="rounded-lg border border-slate-300 bg-white px-2 py-1 text-xs font-semibold"
                        >
                          <option value="PENDING">PENDING</option>
                          <option value="APPROVED">APPROVED</option>
                          <option value="REJECTED">REJECTED</option>
                        </select>
                      </td>
                      <td className="px-4 py-3">
                        <select
                          value={center.availabilityStatus || "OCCUPIED"}
                          onChange={(e) => updateAvailability(center, e.target.value)}
                          className="rounded-lg border border-slate-300 bg-white px-2 py-1 text-xs font-semibold"
                        >
                          <option value="AVAILABLE">AVAILABLE</option>
                          <option value="OCCUPIED">OCCUPIED</option>
                        </select>
                      </td>
                      <td className="px-4 py-3">
                        <button onClick={() => setSelectedCenterDetails(center)} className="inline-flex items-center gap-1 rounded-lg bg-cyan-50 px-3 py-1.5 text-xs font-semibold text-cyan-700 hover:bg-cyan-100">
                          <Eye className="h-3 w-3" /> View
                        </button>
                      </td>
                      <td className="px-4 py-3">
                        <button onClick={() => openEdit(center)} className="inline-flex items-center gap-1 rounded-lg bg-blue-50 px-3 py-1.5 text-xs font-semibold text-blue-700 hover:bg-blue-100">
                          <Edit2 className="h-3 w-3" /> Edit
                        </button>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>

      {selectedCenterDetails ? (
        <CenterDetailsModal center={selectedCenterDetails} onClose={() => setSelectedCenterDetails(null)} canRefreshLocality>
          <div className="space-y-4">
            <div className="grid grid-cols-2 gap-4">
              <div className="rounded-lg bg-cyan-50 p-4 border border-cyan-200">
                <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Status</p>
                <p className={`text-lg font-bold mt-2 ${selectedCenterDetails.status === "APPROVED" ? "text-emerald-600" : selectedCenterDetails.status === "REJECTED" ? "text-red-600" : "text-amber-600"}`}>
                  {selectedCenterDetails.status || "PENDING"}
                </p>
              </div>
              <div className="rounded-lg bg-slate-50 p-4">
                <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Availability</p>
                <p className={`text-lg font-bold mt-2 ${selectedCenterDetails.availabilityStatus === "OCCUPIED" ? "text-slate-600" : "text-cyan-600"}`}>
                  {selectedCenterDetails.availabilityStatus || "AVAILABLE"}
                </p>
              </div>
            </div>

            {(selectedCenterDetails.images || []).length > 0 && (
              <div className="rounded-2xl border border-slate-200 p-4">
                <h3 className="text-sm font-semibold text-slate-900 mb-3">Gallery</h3>
                <div className="flex flex-wrap gap-2">
                  {selectedCenterDetails.images.map((imageLink, index) => (
                    <a
                      key={`${selectedCenterDetails.id}-gallery-${index}`}
                      href={imageLink}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center gap-2 rounded-full border border-cyan-200 bg-cyan-50 px-3 py-2 text-sm font-medium text-cyan-700 hover:bg-cyan-100"
                    >
                      <Image className="h-4 w-4" />
                      View {index + 1}
                    </a>
                  ))}
                </div>
              </div>
            )}

            {(selectedCenterDetails.verificationDocuments || []).length > 0 && (
              <div className="rounded-2xl border border-slate-200 p-4">
                <h3 className="text-sm font-semibold text-slate-900 mb-3">Documents</h3>
                <div className="flex flex-wrap gap-2">
                  {selectedCenterDetails.verificationDocuments.map((doc, index) => (
                    <a
                      key={`${selectedCenterDetails.id}-doc-${index}`}
                      href={doc}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center gap-2 rounded-full border border-amber-200 bg-amber-50 px-3 py-2 text-sm font-medium text-amber-700 hover:bg-amber-100"
                    >
                      <FileText className="h-4 w-4" />
                      Doc {index + 1}
                    </a>
                  ))}
                </div>
              </div>
            )}
          </div>
        </CenterDetailsModal>
      ) : null}

      {showEdit ? (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <form onSubmit={saveCenter} className="bg-white w-full max-w-2xl rounded-2xl p-6 space-y-4 border border-slate-200">
            <h2 className="text-xl font-bold text-slate-900">Edit Center</h2>
            <div className="grid md:grid-cols-2 gap-4">
              <div>
                <label className="text-sm font-medium text-slate-700">Name</label>
                <input value={editCenter.name} onChange={(e) => setEditCenter((c) => ({ ...c, name: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Address</label>
                <input value={editCenter.address} onChange={(e) => setEditCenter((c) => ({ ...c, address: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Owner Name</label>
                <input value={editCenter.ownerName} onChange={(e) => setEditCenter((c) => ({ ...c, ownerName: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Owner Email</label>
                <input value={editCenter.ownerEmail} onChange={(e) => setEditCenter((c) => ({ ...c, ownerEmail: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Monthly Price</label>
                <input type="number" value={editCenter.monthlyPrice} onChange={(e) => setEditCenter((c) => ({ ...c, monthlyPrice: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Yearly Price</label>
                <input type="number" value={editCenter.yearlyPrice} onChange={(e) => setEditCenter((c) => ({ ...c, yearlyPrice: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Seating Capacity</label>
                <input type="number" value={editCenter.seatingCapacity} onChange={(e) => setEditCenter((c) => ({ ...c, seatingCapacity: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Area (sq ft)</label>
                <input type="number" value={editCenter.areaSquareFeet} onChange={(e) => setEditCenter((c) => ({ ...c, areaSquareFeet: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
              </div>
            </div>
            <div>
              <label className="text-sm font-medium text-slate-700">Description</label>
              <textarea rows="3" value={editCenter.description} onChange={(e) => setEditCenter((c) => ({ ...c, description: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
            </div>
            <div className="grid md:grid-cols-2 gap-4">
              <div>
                <label className="text-sm font-medium text-slate-700">Status</label>
                <select value={editCenter.status} onChange={(e) => setEditCenter((c) => ({ ...c, status: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2">
                  <option value="PENDING">PENDING</option>
                  <option value="APPROVED">APPROVED</option>
                  <option value="REJECTED">REJECTED</option>
                </select>
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Availability</label>
                <select value={editCenter.availabilityStatus} onChange={(e) => setEditCenter((c) => ({ ...c, availabilityStatus: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2">
                  <option value="AVAILABLE">AVAILABLE</option>
                  <option value="OCCUPIED">OCCUPIED</option>
                </select>
              </div>
            </div>
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setShowEdit(false)} className="px-4 py-2 rounded-lg bg-slate-100 text-slate-700">Cancel</button>
              <button type="submit" disabled={saving} className="px-4 py-2 rounded-lg bg-blue-600 text-white disabled:opacity-50">{saving ? "Saving..." : "Save Center"}</button>
            </div>
          </form>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
