export default function PageHeader({
  eyebrow,
  title,
  description,
  actions,
  theme = "client",
}) {
  const eyebrowColors = {
    client: "text-brand-600",
    partner: "text-partner-600",
    admin: "text-admin-600",
  };

  return (
    <div className="mb-8 flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
      <div className="animate-fade-in">
        {eyebrow ? (
          <p
            className={`mb-2 text-xs font-bold uppercase tracking-[0.2em] ${
              eyebrowColors[theme] || eyebrowColors.client
            }`}
          >
            {eyebrow}
          </p>
        ) : null}
        <h1 className="text-2xl font-extrabold tracking-tight text-slate-900 md:text-3xl">
          {title}
        </h1>
        {description ? (
          <p className="mt-2 max-w-2xl text-sm leading-relaxed text-slate-500 md:text-base">
            {description}
          </p>
        ) : null}
      </div>
      {actions ? <div className="flex flex-wrap items-center gap-2">{actions}</div> : null}
    </div>
  );
}
