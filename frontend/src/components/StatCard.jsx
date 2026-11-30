export default function StatCard({ label, value, icon: Icon, accent = "slate", loading = false }) {
  const accents = {
    slate: "bg-slate-100 text-slate-600",
    brand: "bg-brand-100 text-brand-600",
    partner: "bg-partner-100 text-partner-600",
    admin: "bg-indigo-100 text-admin-600",
    amber: "bg-amber-100 text-amber-600",
    rose: "bg-rose-100 text-rose-600",
  };

  return (
    <div className="card-hover p-5 md:p-6">
      <div className="mb-4 flex items-start justify-between gap-3">
        <p className="text-sm font-semibold text-slate-500">{label}</p>
        {Icon ? (
          <span className={`flex h-9 w-9 items-center justify-center rounded-xl ${accents[accent] || accents.slate}`}>
            <Icon className="h-4 w-4" />
          </span>
        ) : null}
      </div>
      <p className="text-2xl font-extrabold tracking-tight text-slate-900 md:text-3xl">
        {loading ? (
          <span className="inline-block h-8 w-16 animate-pulse rounded-lg bg-slate-200" />
        ) : (
          value
        )}
      </p>
    </div>
  );
}
