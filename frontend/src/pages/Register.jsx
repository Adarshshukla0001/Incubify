import { useState } from "react";
import { useNavigate, Link } from "react-router-dom";
import { UserPlus, Mail, Lock, User } from "lucide-react";
import api from "../services/api";
import AuthLayout from "../components/AuthLayout";

function Register() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ name: "", email: "", password: "" });
  const [message, setMessage] = useState("");
  const [loading, setLoading] = useState(false);

  const handleChange = (e) => {
    setForm({ ...form, [e.target.name]: e.target.value });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    try {
      setLoading(true);
      setMessage("");
      await api.post("/api/users/client/register", form);
      setMessage("Account created! Redirecting to login...");
      setTimeout(() => navigate("/login"), 1200);
    } catch {
      setMessage("Registration failed. Email may already be in use.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout
      theme="client"
      title="Create Your Account"
      subtitle="Join as a founder and start discovering incubation centers today."
      footer={
        <>
          Already registered?{" "}
          <Link to="/login" className="font-semibold text-brand-600 hover:underline">
            Sign in
          </Link>
        </>
      }
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label className="mb-1.5 flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-slate-500">
            <User className="h-3.5 w-3.5" /> Full Name
          </label>
          <input
            type="text"
            name="name"
            placeholder="Your full name"
            className="input-field"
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
            placeholder="you@startup.com"
            className="input-field"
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
            placeholder="Create a strong password"
            className="input-field"
            onChange={handleChange}
            required
          />
        </div>

        <button type="submit" className="btn-primary w-full" disabled={loading}>
          <UserPlus className="h-4 w-4" />
          {loading ? "Creating account..." : "Create Account"}
        </button>
      </form>

      {message ? (
        <p
          className={`mt-4 text-center text-sm font-medium ${
            message.includes("created") ? "text-brand-600" : "text-rose-600"
          }`}
        >
          {message}
        </p>
      ) : null}
    </AuthLayout>
  );
}

export default Register;
