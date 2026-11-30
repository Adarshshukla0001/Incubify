import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { LogIn, Mail, Lock } from "lucide-react";
import api from "../services/api";
import AuthLayout from "../components/AuthLayout";

function PartnerLogin() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ email: "", password: "" });
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState("");

  const handleChange = (e) => {
    setForm({ ...form, [e.target.name]: e.target.value });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    try {
      setLoading(true);
      setMessage("");
      const res = await api.post("/api/users/partner/login", form);
      const token = typeof res.data === "string" ? res.data : res.data?.token;
      localStorage.removeItem("token");
      if (token) {
        localStorage.setItem("partnerToken", token);
      }
      navigate("/partner-dashboard");
    } catch {
      setMessage("Invalid partner credentials. Please try again.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout
      theme="partner"
      title="Welcome, Partner"
      subtitle="Access your workspace to manage centers and respond to founder requests."
      footer={
        <>
          New partner?{" "}
          <Link to="/partner/register" className="font-semibold text-partner-600 hover:underline">
            Register your center
          </Link>
        </>
      }
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label className="mb-1.5 flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-slate-500">
            <Mail className="h-3.5 w-3.5" /> Email
          </label>
          <input
            type="email"
            name="email"
            placeholder="partner@center.com"
            className="input-field-partner"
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
            placeholder="Enter your password"
            className="input-field-partner"
            onChange={handleChange}
            required
          />
        </div>

        <button type="submit" className="btn-partner w-full" disabled={loading}>
          <LogIn className="h-4 w-4" />
          {loading ? "Signing in..." : "Partner Sign In"}
        </button>
      </form>

      {message ? (
        <p className="mt-4 text-center text-sm font-medium text-rose-600">{message}</p>
      ) : null}
    </AuthLayout>
  );
}

export default PartnerLogin;
