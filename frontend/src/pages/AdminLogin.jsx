import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Shield, Mail, Lock, LogIn } from "lucide-react";
import api from "../services/api";
import AuthLayout from "../components/AuthLayout";

function AdminLogin() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ email: "", password: "" });
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState("");

  const handleChange = (e) => {
    setForm({ ...form, [e.target.name]: e.target.value });
  };

  const login = async (e) => {
    e.preventDefault();
    try {
      setLoading(true);
      setMessage("");
      const res = await api.post("/api/users/admin/login", form);
      const token = typeof res.data === "string" ? res.data : res.data?.token;
      localStorage.removeItem("partnerToken");
      if (token) {
        localStorage.setItem("token", token);
      }
      navigate("/admin/dashboard");
    } catch {
      setMessage("Invalid admin credentials.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout
      theme="admin"
      title="Admin Sign In"
      subtitle="Manage users, partners, centers, and platform approvals."
    >
      <form onSubmit={login} className="space-y-4">
        <div>
          <label className="mb-1.5 flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-slate-500">
            <Mail className="h-3.5 w-3.5" /> Admin Email
          </label>
          <input
            type="email"
            name="email"
            placeholder="admin@incubify.com"
            className="input-field-admin"
            onChange={handleChange}
            required
          />
        </div>

        <div>
          <label className="mb-1.5 flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-slate-500">
            <Lock className="h-3.5 w-3.5" /> Password
          </label>
          <input
            type="password"
            name="password"
            placeholder="Enter admin password"
            className="input-field-admin"
            onChange={handleChange}
            required
          />
        </div>

        <button type="submit" className="btn-admin w-full" disabled={loading}>
          <Shield className="h-4 w-4" />
          {loading ? "Verifying..." : "Admin Login"}
        </button>
      </form>

      {message ? (
        <p className="mt-4 text-center text-sm font-medium text-rose-600">{message}</p>
      ) : null}

      <p className="mt-4 text-center text-xs text-slate-400">
        Restricted access — authorized personnel only
      </p>
    </AuthLayout>
  );
}

export default AdminLogin;
