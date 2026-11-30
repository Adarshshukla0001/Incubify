import { NavLink, useNavigate } from "react-router-dom";
import {
  Building2,
  CheckCircle2,
  FileText,
  LayoutDashboard,
  LogOut,
  User,
  UserCog,
  Users,
  X,
} from "lucide-react";
import logo from "../assets/logo.png";

const items = [
  { key: "dashboard", label: "Dashboard", icon: LayoutDashboard, path: "/admin/dashboard" },
  { key: "users", label: "Users", icon: Users, path: "/admin/users" },
  { key: "partners", label: "Partners", icon: UserCog, path: "/admin/partners" },
  { key: "centers", label: "Centers", icon: Building2, path: "/admin/centers" },
  { key: "approvals", label: "Approvals", icon: CheckCircle2, path: "/admin/approvals" },
  { key: "bookings", label: "Bookings", icon: FileText, path: "/admin/bookings" },
];

export default function AdminSidebar({ active = "dashboard", mobileOpen = false, onClose, user = null }) {
  const navigate = useNavigate();

  const handleLogout = () => {
    localStorage.removeItem("token");
    navigate("/admin/login");
  };

  const sidebarContent = (
    <>
      {/* Top Section */}
      <div className="mb-6 flex items-center justify-between gap-3 shrink-0">
        <div className="flex items-center gap-3">
          <img src={logo} alt="Incubify" className="h-11 w-11 object-contain drop-shadow-sm" loading="lazy" />
          <div>
            <p className="text-lg font-extrabold tracking-tight text-white">{user?.name || "Incubify"}</p>
            <p className="text-[11px] font-semibold uppercase tracking-wider text-indigo-400">
              {user?.name ? "Super Admin" : "Admin Panel"}
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={onClose}
          className="rounded-lg p-1.5 text-slate-400 transition hover:bg-white/10 hover:text-white md:hidden"
          aria-label="Close menu"
        >
          <X className="h-5 w-5" />
        </button>
      </div>

      {/* Scrollable Middle Section */}
      <nav className="flex-1 space-y-1.5 overflow-y-auto pr-1">
        {items.map((item) => {
          const Icon = item.icon;
          const isActive = active === item.key;
          return (
            <NavLink
              key={item.key}
              to={item.path}
              onClick={onClose}
              className={`flex w-full items-center gap-3 rounded-xl px-4 py-3 text-sm font-semibold transition ${
                isActive
                  ? "bg-admin-600 text-white shadow-md"
                  : "text-slate-300 hover:bg-white/8 hover:text-white"
              }`}
            >
              <Icon className="h-[18px] w-[18px] shrink-0" />
              {item.label}
            </NavLink>
          );
        })}
      </nav>

      {/* Bottom Section */}
      <div className="mt-6 pt-4 border-t border-slate-800 shrink-0">
        <button
          type="button"
          onClick={handleLogout}
          className="flex w-full items-center justify-center gap-2 rounded-xl border border-white/10 px-4 py-3 text-sm font-semibold text-slate-300 transition hover:border-rose-500/30 hover:bg-rose-500/10 hover:text-rose-300"
        >
          <LogOut className="h-4 w-4" />
          Logout
        </button>
      </div>
    </>
  );

  return (
    <>
      {/* Desktop Sidebar */}
      <aside className="fixed left-0 top-0 h-screen w-72 shrink-0 flex flex-col bg-gradient-to-b from-slate-950 via-slate-900 to-slate-950 p-6 md:flex hidden">
        {sidebarContent}
      </aside>

      {/* Mobile Sidebar */}
      <aside
        className={`fixed inset-y-0 left-0 z-50 flex w-72 flex-col bg-gradient-to-b from-slate-950 via-slate-900 to-slate-950 p-6 shadow-2xl transition-transform duration-300 md:hidden ${
          mobileOpen ? "translate-x-0" : "-translate-x-full"
        }`}
      >
        {sidebarContent}
      </aside>
    </>
  );
}
