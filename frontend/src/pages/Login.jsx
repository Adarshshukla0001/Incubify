import { useState } from "react";
import { useNavigate, Link } from "react-router-dom";
import { LogIn, Mail, Lock } from "lucide-react";
import api from "../services/api";
import AuthLayout from "../components/AuthLayout";

function Login() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ email: "", password: "" });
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
      const res = await api.post("/api/users/client/login", form);
      const token = typeof res.data === "string" ? res.data : res.data?.token;
      localStorage.removeItem("partnerToken");
      if (token) {
        localStorage.setItem("token", token);
      }
      setMessage("Welcome back! Redirecting...");
      setTimeout(() => navigate("/dashboard"), 900);
    } catch {
      setMessage("Invalid email or password. Please try again.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout
      theme="client"
      title="Welcome Back"
      subtitle="Sign in to discover incubation centers and track your requests."
      footer={
        <>
          Don&apos;t have an account?{" "}
          <Link to="/register" className="font-semibold text-brand-600 hover:underline">
            Create one free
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
            placeholder="Enter your password"
            className="input-field"
            onChange={handleChange}
            required
          />
        </div>

        <button type="submit" className="btn-primary w-full" disabled={loading}>
          <LogIn className="h-4 w-4" />
          {loading ? "Signing in..." : "Sign In"}
        </button>
      </form>

      {message ? (
        <p
          className={`mt-4 text-center text-sm font-medium ${
            message.includes("Welcome") ? "text-brand-600" : "text-rose-600"
          }`}
        >
          {message}
        </p>
      ) : null}
    </AuthLayout>
  );
}

export default Login;
