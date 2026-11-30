import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Edit2, Search, Eye, X } from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";

const emptyEditForm = {
  id: "",
  name: "",
  email: "",
};

export default function AdminUsers() {
  const navigate = useNavigate();
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [query, setQuery] = useState("");
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);
  const [showEdit, setShowEdit] = useState(false);
  const [editForm, setEditForm] = useState(emptyEditForm);
  const [selectedUser, setSelectedUser] = useState(null);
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
      const [usersRes, userRes] = await Promise.all([
        api.get("/api/users"),
        api.get("/api/users/me")
      ]);
      setUsers(usersRes.data || []);
      setUser(userRes.data);
    } catch (err) {
      setError(err.response?.data || "Unable to load users");
    } finally {
      setLoading(false);
    }
  };

  const openEdit = (user) => {
    setEditForm({
      id: user.id,
      name: user.name || "",
      email: user.email || "",
    });
    setShowEdit(true);
  };

  const handleSaveUser = async (event) => {
    event.preventDefault();
    try {
      setSaving(true);
      const response = await api.put(`/api/users/${editForm.id}`, {
        name: editForm.name,
        email: editForm.email,
        role: "CLIENT",
      });
      const updated = response.data;
      setUsers((current) => current.map((u) => (u.id === updated.id ? updated : u)));
      if (selectedUser?.id === updated.id) {
        setSelectedUser(updated);
      }
      setShowEdit(false);
      setEditForm(emptyEditForm);
    } catch (err) {
      setError(err.response?.data || "Unable to update user");
    } finally {
      setSaving(false);
    }
  };

  const updateStatus = async (user, nextStatus) => {
    try {
      const response = await api.patch(`/api/users/${user.id}/status/${nextStatus}`);
      const updated = response.data;
      setUsers((current) => current.map((u) => (u.id === updated.id ? updated : u)));
      if (selectedUser?.id === updated.id) {
        setSelectedUser(updated);
      }
    } catch (err) {
      setError(err.response?.data || "Unable to update status");
    }
  };

  const visibleUsers = users.filter((u) => {
    const role = (u.role || "").toUpperCase();
    if (role !== "CLIENT") {
      return false;
    }
    const q = query.toLowerCase();
    return (u.name || "").toLowerCase().includes(q) || (u.email || "").toLowerCase().includes(q);
  });

  return (
    <DashboardLayout role="admin" adminActive="users" user={user}>
        <PageHeader
          theme="admin"
          eyebrow="Admin Panel"
          title="Users"
          description="View, edit and deactivate users."
        />

        {error ? <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700 mb-4">{error}</div> : null}

        <div className="bg-white rounded-2xl shadow-sm overflow-hidden border border-slate-200">
          <div className="p-4 border-b border-slate-200">
            <div className="bg-slate-50 rounded-xl px-4 py-3 flex items-center gap-2 w-full md:w-auto">
              <Search size={18} className="text-slate-400" />
              <input 
                value={query} 
                onChange={(e) => setQuery(e.target.value)} 
                placeholder="Search users..." 
                className="outline-none bg-transparent w-full"
              />
            </div>
          </div>
          {loading ? (
            <div className="p-8 text-center text-slate-500">Loading users...</div>
          ) : visibleUsers.length === 0 ? (
            <div className="p-8 text-center text-slate-500">No users found</div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead className="bg-slate-50 text-slate-600">
                  <tr>
                    <th className="text-left px-4 py-3">Name</th>
                    <th className="text-left px-4 py-3">Email</th>
                    <th className="text-left px-4 py-3">View</th>
                    <th className="text-left px-4 py-3">Edit</th>
                    <th className="text-left px-4 py-3">Status</th>
                  </tr>
                </thead>
                <tbody>
                  {visibleUsers.map((user) => (
                    <tr key={user.id} className="border-t border-slate-100">
                      <td className="px-4 py-3 font-medium text-slate-900">{user.name || "-"}</td>
                      <td className="px-4 py-3 text-slate-700">{user.email || "-"}</td>
                      <td className="px-4 py-3">
                        <button onClick={() => setSelectedUser(user)} className="px-3 py-1 rounded-lg bg-cyan-50 text-cyan-700 text-xs font-semibold inline-flex items-center gap-1">
                          <Eye className="h-3 w-3" /> View
                        </button>
                      </td>
                      <td className="px-4 py-3">
                        <button onClick={() => openEdit(user)} className="px-3 py-1 rounded-lg bg-blue-50 text-blue-700 text-xs font-semibold inline-flex items-center gap-1">
                          <Edit2 className="h-3 w-3" /> Edit
                        </button>
                      </td>
                      <td className="px-4 py-3">
                        <select
                          value={user.status ? "ACTIVE" : "INACTIVE"}
                          onChange={(e) => updateStatus(user, e.target.value === "ACTIVE")}
                          className="rounded-lg border border-slate-300 bg-white px-2 py-1 text-xs font-semibold"
                        >
                          <option value="ACTIVE">Active</option>
                          <option value="INACTIVE">Inactive</option>
                        </select>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

      {showEdit ? (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <form onSubmit={handleSaveUser} className="bg-white w-full max-w-lg rounded-2xl p-6 space-y-4 border border-slate-200">
            <h2 className="text-xl font-bold text-slate-900">Edit User</h2>
            <div>
              <label className="text-sm font-medium text-slate-700">Name</label>
              <input value={editForm.name} onChange={(e) => setEditForm((c) => ({ ...c, name: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
            </div>
            <div>
              <label className="text-sm font-medium text-slate-700">Email</label>
              <input value={editForm.email} onChange={(e) => setEditForm((c) => ({ ...c, email: e.target.value }))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
            </div>
            <div>
              <label className="text-sm font-medium text-slate-700">Role</label>
              <input value="CLIENT" disabled className="mt-1 w-full rounded-lg border border-slate-300 bg-slate-50 px-3 py-2 text-slate-600" />
            </div>
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setShowEdit(false)} className="px-4 py-2 rounded-lg bg-slate-100 text-slate-700">Cancel</button>
              <button type="submit" disabled={saving} className="px-4 py-2 rounded-lg bg-blue-600 text-white disabled:opacity-50">{saving ? "Saving..." : "Save"}</button>
            </div>
          </form>
        </div>
      ) : null}

      {selectedUser ? (
        <div className="fixed inset-0 z-50 bg-slate-950/70 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="w-full max-w-xl rounded-2xl bg-white border border-slate-200 shadow-2xl">
            <div className="px-5 py-4 border-b border-slate-200 flex items-center justify-between">
              <h2 className="text-xl font-bold text-slate-900">Client Details</h2>
              <button onClick={() => setSelectedUser(null)} className="rounded-full p-2 hover:bg-slate-100 text-slate-500">
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="p-5 space-y-3 text-sm">
              <p><span className="font-semibold text-slate-700">Name:</span> <span className="text-slate-900">{selectedUser.name || "-"}</span></p>
              <p><span className="font-semibold text-slate-700">Email:</span> <span className="text-slate-900">{selectedUser.email || "-"}</span></p>
              <p><span className="font-semibold text-slate-700">Role:</span> <span className="text-slate-900">{selectedUser.role || "CLIENT"}</span></p>
              <p><span className="font-semibold text-slate-700">Status:</span> <span className="text-slate-900">{selectedUser.status ? "Active" : "Inactive"}</span></p>
            </div>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
