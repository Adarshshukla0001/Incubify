import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Building2, Mail, Lock, UserPlus } from "lucide-react";
import api from "../services/api";
import AuthLayout from "../components/AuthLayout";

function PartnerRegister() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ name: "", email: "", password: "" });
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
      await api.post("/api/users/partner/register", form);
      setMessage("Registration successful! Redirecting to login...");
      setTimeout(() => navigate("/partner/login"), 1200);
    } catch {
      setMessage("Registration failed. Email may already be registered.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout
      theme="partner"
      title="Become a Partner"
      subtitle="List your incubation center and connect with startups looking for the right space."
      footer={
        <>
          Already a partner?{" "}
          <Link to="/partner/login" className="font-semibold text-partner-600 hover:underline">
            Sign in
          </Link>
        </>
      }
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label className="mb-1.5 flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-slate-500">
            <Building2 className="h-3.5 w-3.5" /> Organization Name
          </label>
          <input
            type="text"
            name="name"
            placeholder="Your center or company name"
            className="input-field-partner"
            onChange={handleChange}
            required
          />
        </div>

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
            placeholder="Create a secure password"
            className="input-field-partner"
            onChange={handleChange}
            required
          />
        </div>

        <button type="submit" className="btn-partner w-full" disabled={loading}>
          <UserPlus className="h-4 w-4" />
          {loading ? "Registering..." : "Register as Partner"}
        </button>
      </form>

      {message ? (
        <p
          className={`mt-4 text-center text-sm font-medium ${
            message.includes("successful") ? "text-partner-600" : "text-rose-600"
          }`}
        >
          {message}
        </p>
      ) : null}
    </AuthLayout>
  );
}

export default PartnerRegister;
