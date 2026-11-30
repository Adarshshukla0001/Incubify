import { NavLink, useNavigate } from "react-router-dom";
import {
  Building2,
  CheckCircle2,
  CreditCard,
  Edit3,
  LayoutDashboard,
  ListChecks,
  LogOut,
  Search,
  User,
  Wallet,
  X,
} from "lucide-react";
import logo from "../assets/logo.png";

const clientLinks = [
  { to: "/dashboard", label: "Dashboard", icon: LayoutDashboard },
  { to: "/client/search", label: "Search & Compare", icon: Search },
  { to: "/client/planner", label: "Resource Planner", icon: Building2 },
  { to: "/client/requests", label: "My Requests", icon: ListChecks },
  { to: "/client/approved", label: "Approved", icon: CheckCircle2 },
  { to: "/client/bookings", label: "My Bookings", icon: Wallet },
];

const partnerLinks = [
  { to: "/partner-dashboard", label: "Dashboard", icon: LayoutDashboard },
  { to: "/partner/centers", label: "My Centers", icon: Building2 },
  { to: "/partner/requests", label: "Booking Requests", icon: CheckCircle2 },
  { to: "/partner/bookings", label: "Confirmed Bookings", icon: Wallet },
];

export default function Sidebar({ role = "client", mobileOpen = false, onClose, user = null }) {
  const navigate = useNavigate();
  const isPartner = role === "partner";
  const links = isPartner ? partnerLinks : clientLinks;
  const activeClass = isPartner ? "bg-partner-600 text-white shadow-md" : "bg-brand-600 text-white shadow-md";
  const accentText = isPartner ? "text-partner-400" : "text-brand-400";

  const logout = () => {
    localStorage.removeItem("token");
    localStorage.removeItem("partnerToken");
    navigate(isPartner ? "/partner/login" : "/login");
  };

  const goToProfile = () => {
    navigate(isPartner ? "/partner/profile" : "/client/profile");
    if (onClose) onClose();
  };

  const sidebarContent = (
    <>
      {/* Top Section - Logo/Profile */}
      <div className="mb-6 flex items-center justify-between gap-3 shrink-0">
        <div className="flex items-center gap-3">
          {user ? (
            <>
              <div className="h-11 w-11 rounded-full bg-slate-700 flex items-center justify-center overflow-hidden">
                {user.profilePicture ? (
                  <img src={user.profilePicture} alt={user.name} className="h-full w-full object-cover" loading="lazy" />
                ) : (
                  <User className="h-6 w-6 text-slate-400" />
                )}
              </div>
              <div className="flex items-center gap-2">
                <div>
                  <p className="text-sm font-bold tracking-tight text-white">{user.name || "User"}</p>
                  <p className={`text-[10px] font-semibold uppercase tracking-wider ${accentText}`}>
                    {isPartner ? "Partner Portal" : "Client Portal"}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={goToProfile}
                  className="rounded-lg p-1 text-slate-400 transition hover:bg-white/10 hover:text-white"
                  aria-label="Edit Profile"
                >
                  <Edit3 className="h-4 w-4" />
                </button>
              </div>
            </>
          ) : (
            <>
              <img src={logo} alt="Incubify" className="h-11 w-11 object-contain drop-shadow-sm" loading="lazy" />
              <div>
                <p className="text-lg font-extrabold tracking-tight">Incubify</p>
                <p className={`text-[11px] font-semibold uppercase tracking-wider ${accentText}`}>
                  {isPartner ? "Partner Portal" : "Client Portal"}
                </p>
              </div>
            </>
          )}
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
        {links.map(({ to, label, icon: Icon }) => (
          <NavLink
            key={to}
            to={to}
            onClick={onClose}
            className={({ isActive }) =>
              `flex w-full items-center gap-3 rounded-xl px-4 py-3 text-sm font-semibold transition ${
                isActive ? activeClass : "text-slate-300 hover:bg-white/8 hover:text-white"
              }`
            }
          >
            <Icon className="h-[18px] w-[18px] shrink-0" />
            {label}
          </NavLink>
        ))}
      </nav>

      {/* Bottom Section - Logout */}
      <div className="mt-6 pt-4 border-t border-slate-800 shrink-0">
        <button
          type="button"
          onClick={logout}
          className="flex w-full items-center gap-3 rounded-xl border border-white/10 px-4 py-3 text-sm font-semibold text-slate-300 transition hover:border-rose-500/30 hover:bg-rose-500/10 hover:text-rose-300"
        >
          <LogOut className="h-[18px] w-[18px]" />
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
