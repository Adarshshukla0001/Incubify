import { Link } from "react-router-dom";
import logo from "../assets/logo.png";

const themes = {
  client: {
    badge: "Client Portal",
    badgeClass: "text-brand-600",
    gradient: "page-gradient",
    accentRing: "ring-brand-500/30",
  },
  partner: {
    badge: "Partner Portal",
    badgeClass: "text-partner-600",
    gradient: "page-gradient-partner",
    accentRing: "ring-partner-500/30",
  },
  admin: {
    badge: "Admin Panel",
    badgeClass: "text-admin-600",
    gradient: "page-gradient-admin",
    accentRing: "ring-admin-500/30",
  },
};

export default function AuthLayout({
  theme = "client",
  title,
  subtitle,
  children,
  footer,
  backLink = "/",
  backLabel = "Back to Home",
}) {
  const t = themes[theme] || themes.client;

  return (
    <div className={`${t.gradient} flex min-h-screen items-center justify-center px-4 py-10`}>
      <div className="w-full max-w-md animate-slide-up">
        <div className={`card overflow-hidden ring-1 ${t.accentRing}`}>
          <div className="border-b border-slate-100 bg-gradient-to-b from-white to-slate-50/80 px-8 pb-6 pt-8 text-center">
            <Link to="/" className="inline-flex flex-col items-center gap-2">
              <img
                src={logo}
                alt="Incubify"
                className="h-16 w-16 object-contain drop-shadow-md transition hover:scale-105"
                loading="lazy"
              />
              <div>
                <p className="text-xl font-extrabold tracking-tight text-slate-900">Incubify</p>
                <p className={`text-[11px] font-bold uppercase tracking-[0.18em] ${t.badgeClass}`}>
                  {t.badge}
                </p>
              </div>
            </Link>
          </div>

          <div className="px-8 py-7">
            <div className="mb-6 text-center">
              <h1 className="text-2xl font-bold text-slate-900">{title}</h1>
              {subtitle ? (
                <p className="mt-2 text-sm leading-relaxed text-slate-500">{subtitle}</p>
              ) : null}
            </div>

            {children}

            {footer ? <div className="mt-6 text-center text-sm text-slate-600">{footer}</div> : null}

            <div className="mt-5 text-center">
              <Link
                to={backLink}
                className="text-sm font-medium text-slate-500 transition hover:text-slate-800"
              >
                ← {backLabel}
              </Link>
            </div>
          </div>
        </div>

        <p className="mt-6 text-center text-xs text-slate-400">
          Intelligent Incubation Center Discovery Platform
        </p>
      </div>
    </div>
  );
}
