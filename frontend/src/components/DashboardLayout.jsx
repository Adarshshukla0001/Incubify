import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { Menu, X, User, Edit3 } from "lucide-react";
import logo from "../assets/logo.png";
import Sidebar from "./Sidebar";
import AdminSidebar from "../pages/AdminSidebar";
import NotificationBell from "./NotificationBell";

export default function DashboardLayout({ role = "client", adminActive, children, user = null }) {
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);

  const portalLabels = {
    client: { title: "Client Portal", color: "text-brand-600", profilePath: "/client/profile" },
    partner: { title: "Partner Portal", color: "text-partner-600", profilePath: "/partner/profile" },
    admin: { title: "Admin Panel", color: "text-admin-600", profilePath: "/admin/profile" },
  };

  const portal = portalLabels[role] || portalLabels.client;

  return (
    <div className="dashboard-bg flex min-h-screen">
      {role === "admin" ? (
        <AdminSidebar
          active={adminActive}
          mobileOpen={mobileOpen}
          onClose={() => setMobileOpen(false)}
          user={user}
        />
      ) : (
        <Sidebar
          role={role}
          mobileOpen={mobileOpen}
          onClose={() => setMobileOpen(false)}
          user={user}
        />
      )}

      <div className="flex min-w-0 flex-1 flex-col md:pl-72">
        {/* Mobile Header */}
        <header className="sticky top-0 z-30 flex items-center justify-between border-b border-slate-200/80 bg-white/90 px-4 py-3 backdrop-blur-md md:hidden">
          <div className="flex items-center gap-2.5">
            <img src={logo} alt="Incubify" className="h-9 w-9 object-contain" loading="lazy" />
            <div>
              <p className="text-sm font-extrabold text-slate-900">Incubify</p>
              <p className={`text-[10px] font-bold uppercase tracking-wider ${portal.color}`}>
                {portal.title}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => setMobileOpen(true)}
            className="rounded-xl border border-slate-200 bg-white p-2.5 text-slate-700 shadow-sm transition hover:bg-slate-50"
            aria-label="Open menu"
          >
            <Menu className="h-5 w-5" />
          </button>
        </header>

        {/* Notification bell: one instance, left of the menu button on mobile, top-right on desktop */}
        <div className="fixed right-16 top-3 z-30 md:right-8 md:top-4">
          <NotificationBell />
        </div>

        <main className="flex-1 p-5 md:p-8">{children}</main>
      </div>

      {mobileOpen ? (
        <button
          type="button"
          className="fixed inset-0 z-40 bg-slate-950/50 backdrop-blur-sm md:hidden"
          onClick={() => setMobileOpen(false)}
          aria-label="Close menu overlay"
        />
      ) : null}
    </div>
  );
}
