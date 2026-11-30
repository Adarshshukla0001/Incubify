import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Menu,
  Save,
  X,
} from "lucide-react";
import api from "../services/api";
import Sidebar from "../components/Sidebar";
import logo from "../assets/logo.png";

export default function PartnerProfile() {
  const navigate = useNavigate();
  const [menuOpen, setMenuOpen] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [formData, setFormData] = useState({
    name: "",
    email: "",
    password: "",
    role: "PARTNER",
    status: true,
    createdAt: "",
  });

  const tokenExists = useMemo(() => Boolean(localStorage.getItem("partnerToken")), []);

  useEffect(() => {
    if (!tokenExists) {
      navigate("/partner/login");
      return;
    }
    loadProfile();
  }, [navigate, tokenExists]);

  const loadProfile = async () => {
    try {
      setLoading(true);
      setError("");
      const response = await api.get("/api/users/me");
      const user = response.data;
      setFormData({
        name: user.name || "",
        email: user.email || "",
        password: "",
        role: user.role || "PARTNER",
        status: Boolean(user.status),
        createdAt: user.createdAt || "",
      });
    } catch (err) {
      setError(err.response?.data || "Unable to load profile");
    } finally {
      setLoading(false);
    }
  };

  const handleChange = (event) => {
    const { name, value } = event.target;
    setFormData((current) => ({ ...current, [name]: value }));
  };

  const handleSave = async (event) => {
    event.preventDefault();
    try {
      setSaving(true);
      setError("");
      await api.put("/api/users/me", {
        name: formData.name,
        email: formData.email,
        password: formData.password || null,
      });
      setFormData((current) => ({ ...current, password: "" }));
    } catch (err) {
      setError(err.response?.data || "Unable to save profile");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100 flex">
      <Sidebar role="partner" />

      <main className="flex-1 p-6 md:p-8">
        <div className="md:hidden flex items-center justify-between mb-6">
          <div className="flex items-center gap-2">
            <img src={logo} alt="logo" className="h-10 w-10 object-contain" />
            <p className="text-lg font-black text-slate-900">Incubify</p>
          </div>
          <button onClick={() => setMenuOpen((current) => !current)} className="p-2 bg-white rounded-lg">
            {menuOpen ? <X size={20} /> : <Menu size={20} />}
          </button>
        </div>

        {menuOpen ? (
          <div className="mb-6 rounded-3xl bg-slate-950 p-4 text-white md:hidden">
            <div className="space-y-2">
              <button onClick={() => navigate("/partner-dashboard")} className="w-full rounded-2xl px-4 py-3 text-left hover:bg-slate-800">Dashboard</button>
              <button onClick={() => navigate("/partner/centers")} className="w-full rounded-2xl px-4 py-3 text-left hover:bg-slate-800">My Centers</button>
              <button
                onClick={() => {
                  localStorage.removeItem("partnerToken");
                  localStorage.removeItem("token");
                  navigate("/partner/login");
                }}
                className="w-full rounded-2xl px-4 py-3 text-left hover:bg-slate-800"
              >
                Logout
              </button>
            </div>
          </div>
        ) : null}
        <h1 className="text-3xl font-bold text-slate-900 mb-2">My Profile</h1>
        <p className="text-slate-500 mb-6">Update your partner account information.</p>

        {error ? <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700 mb-4">{error}</div> : null}

        <form onSubmit={handleSave} className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4 max-w-3xl">
          {loading ? (
            <p className="text-slate-500">Loading profile...</p>
          ) : (
            <>
              <div className="grid md:grid-cols-2 gap-4">
                <div>
                  <label className="text-sm font-medium text-slate-700">Name</label>
                  <input name="name" value={formData.name} onChange={handleChange} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
                </div>
                <div>
                  <label className="text-sm font-medium text-slate-700">Email</label>
                  <input type="email" name="email" value={formData.email} onChange={handleChange} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
                </div>
                <div>
                  <label className="text-sm font-medium text-slate-700">Role</label>
                  <input value={formData.role} readOnly className="mt-1 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-slate-500" />
                </div>
                <div>
                  <label className="text-sm font-medium text-slate-700">Status</label>
                  <input value={formData.status ? "Active" : "Inactive"} readOnly className="mt-1 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-slate-500" />
                </div>
              </div>

              <div>
                <label className="text-sm font-medium text-slate-700">New Password (optional)</label>
                <input type="password" name="password" value={formData.password} onChange={handleChange} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
              </div>

              <div>
                <label className="text-sm font-medium text-slate-700">Created At</label>
                <input value={formData.createdAt ? new Date(formData.createdAt).toLocaleString() : "-"} readOnly className="mt-1 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-slate-500" />
              </div>

              <button type="submit" disabled={saving} className="inline-flex items-center gap-2 px-5 py-2 rounded-lg bg-cyan-600 hover:bg-cyan-700 text-white font-medium disabled:opacity-60">
                <Save className="h-4 w-4" />
                {saving ? "Saving..." : "Save Profile"}
              </button>
            </>
          )}
        </form>
      </main>
    </div>
  );
}
