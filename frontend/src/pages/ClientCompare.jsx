import { useCallback, useEffect, useRef, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { ArrowLeft, CheckCircle2, Loader2, MapPin, X } from "lucide-react";
import api from "../services/api";
import { clearRequirement, loadRequirement } from "../services/requirement";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";
import { CATEGORY_ORDER, CATEGORY_STYLE, formatDistance } from "../components/LocalityMap";

const money = (value) => (value === null || value === undefined ? "-" : `₹${Number(value).toLocaleString("en-IN")}`);
const score = (value) => (value === null || value === undefined ? null : Number(value).toFixed(1));
const hasPin = (entry) => entry.center.latitude != null && entry.center.longitude != null;
// a missing score is either "never loaded" or "this center has no map location"
const scoreCell = (entry, value) => (score(value) !== null ? `${score(value)} / 10` : hasPin(entry) ? "Not loaded" : "No map location");

const Yes = () => <span className="font-semibold text-emerald-600">Yes</span>;
const No = () => <span className="text-slate-400">No</span>;

const emptyRequirement = { people: "", budget: "", minArea: "", facilityIds: [] };

/** Each row: label, how to show the value, and which "best" key (from the backend) highlights the winner. */
const ROWS = [
  { label: "Location", render: (e) => e.center.address || "-" },
  { label: "Monthly price", best: "lowestPrice", render: (e) => money(e.center.monthlyPrice) },
  { label: "Yearly price", render: (e) => money(e.center.yearlyPrice) },
  { label: "Price per seat / month", render: (e) => money(e.pricePerSeat) },
  { label: "Seating capacity", best: "largestCapacity", render: (e) => e.center.seatingCapacity ?? "-" },
  { label: "Area", best: "largestArea", render: (e) => (e.center.areaSquareFeet ? `${e.center.areaSquareFeet} sq ft` : "-") },
  { label: "Rating", best: "highestRating", render: (e) => (e.center.totalReviews > 0 ? `${e.center.rating} (${e.center.totalReviews} reviews)` : "No reviews yet") },
  {
    label: "Facilities",
    render: (e) =>
      (e.center.amenities || []).length ? (
        <div className="flex flex-wrap gap-1">
          {e.center.amenities.map((a) => (
            <span key={a.id} className="rounded-full bg-emerald-50 px-2 py-0.5 text-[11px] font-semibold text-emerald-700">{a.name}</span>
          ))}
        </div>
      ) : (
        "-"
      ),
  },
  { label: "Connectivity score (transport)", render: (e) => scoreCell(e, e.connectivityScore) },
  { label: "Facilities score (everyday services)", render: (e) => scoreCell(e, e.infrastructureScore) },
  { label: "Neighbourhood score (overall)", best: "bestLocality", render: (e) => scoreCell(e, e.overallScore) },
];

const percentTone = (percent) =>
  percent >= 85 ? "text-emerald-600" : percent >= 70 ? "text-cyan-600" : percent >= 50 ? "text-amber-600" : "text-rose-600";
const barTone = (percent) =>
  percent >= 85 ? "bg-emerald-500" : percent >= 70 ? "bg-cyan-500" : percent >= 50 ? "bg-amber-500" : "bg-rose-500";

export default function ClientCompare() {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const ids = (searchParams.get("ids") || "").split(",").filter(Boolean);
  const idsKey = ids.join(",");

  const [profile, setProfile] = useState(null);
  const [amenities, setAmenities] = useState([]);
  const [amenitiesReady, setAmenitiesReady] = useState(false);
  const [draft, setDraft] = useState(emptyRequirement);
  const [applied, setApplied] = useState(null); // null until the saved requirement has been read
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadingLocality, setLoadingLocality] = useState(false);
  const [localityIssues, setLocalityIssues] = useState([]);
  const [error, setError] = useState("");
  const attempted = useRef("");

  useEffect(() => {
    api.get("/api/users/me").then((res) => setProfile(res.data)).catch(() => navigate("/login"));
    api.get("/api/amenities").then((res) => setAmenities(res.data || [])).catch(() => {}).finally(() => setAmenitiesReady(true));
  }, [navigate]);

  // the requirement saved by the Resource Planner is used automatically
  useEffect(() => {
    if (!amenitiesReady) return;
    const saved = loadRequirement();
    if (saved) {
      const facilityIds = amenities.filter((a) => (saved.facilities || []).includes(a.name)).map((a) => a.id);
      const requirement = { people: saved.people ?? "", budget: saved.budget ?? "", minArea: saved.minArea ?? "", facilityIds };
      setDraft(requirement);
      setApplied(requirement);
    } else {
      setApplied(emptyRequirement);
    }
  }, [amenitiesReady, amenities]);

  const load = useCallback(async () => {
    if (applied === null) return;
    if (idsKey.split(",").filter(Boolean).length < 2) {
      setError("Choose at least two centers to compare.");
      setLoading(false);
      return;
    }
    try {
      setLoading(true);
      setError("");
      const query = new URLSearchParams();
      query.set("ids", idsKey);
      if (applied.people) query.set("people", String(applied.people));
      if (applied.budget) query.set("budget", String(applied.budget));
      if (applied.minArea) query.set("minArea", String(applied.minArea));
      applied.facilityIds.forEach((id) => query.append("amenityIds", id));
      const res = await api.get(`/api/centers/compare?${query.toString()}`);
      setData(res.data);
    } catch (err) {
      setError(typeof err.response?.data === "string" ? err.response.data : "Unable to load the comparison.");
    } finally {
      setLoading(false);
    }
  }, [idsKey, applied]);

  useEffect(() => {
    load();
  }, [load]);

  // neighbourhood data is searched (and saved) one center at a time; it starts by itself
  const loadLocality = useCallback(async (entries) => {
    setLoadingLocality(true);
    setLocalityIssues([]);
    const issues = [];
    for (const entry of entries) {
      const name = entry.center.name;
      if (!hasPin(entry)) {
        issues.push(`${name}: no map location yet (the partner has not set the pin on the map).`);
        continue;
      }
      try {
        const res = await api.get(`/api/locality-intelligence/center/${entry.center.id}`);
        if (res.data.status !== "OK") issues.push(`${name}: ${res.data.message || "the map service did not answer"}`);
      } catch (err) {
        issues.push(`${name}: ${typeof err.response?.data === "string" ? err.response.data : "the request failed"}`);
      }
    }
    setLocalityIssues(issues);
    await load();
    setLoadingLocality(false);
  }, [load]);

  useEffect(() => {
    if (!data || attempted.current === idsKey) return;
    const missing = data.centers.filter((e) => e.overallScore === null || e.overallScore === undefined);
    attempted.current = idsKey;
    if (missing.length > 0) loadLocality(missing);
  }, [data, idsKey, loadLocality]);

  const removeCenter = (id) => setSearchParams({ ids: ids.filter((x) => x !== id).join(",") });

  const toggleFacility = (id) =>
    setDraft((current) => ({
      ...current,
      facilityIds: current.facilityIds.includes(id) ? current.facilityIds.filter((x) => x !== id) : [...current.facilityIds, id],
    }));

  const applyRequirement = (event) => {
    event.preventDefault();
    setApplied({ ...draft });
  };

  const clearAll = () => {
    clearRequirement();
    setDraft(emptyRequirement);
    setApplied(emptyRequirement);
  };

  const missingLocality = data?.centers?.some((e) => e.overallScore === null || e.overallScore === undefined);
  const inputClass = "w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none";
  const verdict = data?.verdict;
  const winner = verdict?.ranking?.[0];

  return (
    <DashboardLayout role="client" user={profile}>
      <PageHeader
        theme="client"
        eyebrow="Client Portal"
        title="Compare Centers"
        description="Compare the details side by side. At the bottom you get one final recommendation: which center is best for you."
        actions={
          <button onClick={() => navigate("/client/search")} className="btn-secondary px-4 py-2">
            <ArrowLeft className="h-4 w-4" /> Back to search
          </button>
        }
      />

      {/* ---- your requirement (used for the final recommendation) ---- */}
      <form onSubmit={applyRequirement} className="card mb-5 space-y-4 p-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <p className="text-sm font-bold text-slate-900">Your requirement</p>
            <p className="text-xs text-slate-500">
              Optional. Fill it (or use the <button type="button" onClick={() => navigate("/client/planner")} className="font-semibold text-brand-600 underline">Resource Planner</button>) so the final score shows how close each center is to YOUR need.
            </p>
          </div>
          <button type="button" onClick={clearAll} className="text-xs font-semibold text-slate-500 underline">Clear</button>
        </div>
        <div className="grid gap-3 md:grid-cols-3">
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Team size (people)</label>
            <input type="number" min="1" className={inputClass} value={draft.people} onChange={(e) => setDraft({ ...draft, people: e.target.value })} />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Monthly budget (₹)</label>
            <input type="number" min="0" className={inputClass} value={draft.budget} onChange={(e) => setDraft({ ...draft, budget: e.target.value })} />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Space needed (sq ft)</label>
            <input type="number" min="0" className={inputClass} value={draft.minArea} onChange={(e) => setDraft({ ...draft, minArea: e.target.value })} />
          </div>
        </div>
        {amenities.length > 0 ? (
          <div>
            <p className="mb-2 text-xs font-semibold text-slate-600">Facilities you need</p>
            <div className="flex flex-wrap gap-2">
              {[...amenities].sort((a, b) => a.name.localeCompare(b.name)).map((a) => (
                <label key={a.id} className={`cursor-pointer rounded-full border px-3 py-1 text-xs font-semibold ${draft.facilityIds.includes(a.id) ? "border-emerald-500 bg-emerald-50 text-emerald-700" : "border-slate-200 text-slate-600"}`}>
                  <input type="checkbox" className="hidden" checked={draft.facilityIds.includes(a.id)} onChange={() => toggleFacility(a.id)} />
                  {a.name}
                </label>
              ))}
            </div>
          </div>
        ) : null}
        <button type="submit" className="btn-primary px-4 py-2 text-sm">Update recommendation</button>
      </form>

      {error ? <div className="alert-error mb-4">{error}</div> : null}

      {loading && !data ? (
        <div className="flex items-center justify-center py-20">
          <Loader2 className="h-8 w-8 animate-spin text-emerald-600" />
        </div>
      ) : null}

      {data ? (
        <>
          {loadingLocality || missingLocality ? (
            <div className="mb-4 flex flex-wrap items-center gap-3 rounded-2xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800">
              {loadingLocality ? <Loader2 className="h-4 w-4 animate-spin" /> : <MapPin className="h-4 w-4" />}
              <span>
                {loadingLocality
                  ? "Searching the map for each center's neighbourhood (the first time can take up to a minute)..."
                  : "Neighbourhood data is not available for some centers."}
              </span>
              {!loadingLocality ? (
                <button onClick={() => loadLocality(data.centers.filter((e) => e.overallScore == null))} className="btn-secondary px-3 py-1.5 text-xs">
                  Try again
                </button>
              ) : null}
            </div>
          ) : null}

          {localityIssues.length > 0 && !loadingLocality ? (
            <ul className="mb-4 list-disc space-y-1 rounded-2xl border border-rose-200 bg-rose-50 p-4 pl-8 text-sm text-rose-700">
              {localityIssues.map((issue) => (<li key={issue}>{issue}</li>))}
            </ul>
          ) : null}

          <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
            <table className="w-full min-w-[640px] border-collapse text-sm">
              <thead>
                <tr className="border-b border-slate-200 align-top">
                  <th className="w-48 bg-slate-50 p-3 text-left text-xs font-semibold uppercase tracking-wide text-slate-500">Center</th>
                  {data.centers.map((entry) => (
                    <th key={entry.center.id} className="min-w-[200px] p-3 text-left">
                      <div className="mb-2 aspect-[16/9] overflow-hidden rounded-xl bg-slate-100">
                        {entry.center.mainImage ? <img src={entry.center.mainImage} alt={entry.center.name} className="h-full w-full object-cover" /> : null}
                      </div>
                      <div className="flex items-start justify-between gap-2">
                        <span className="font-bold text-slate-900">{entry.center.name}</span>
                        {data.centers.length > 2 ? (
                          <button onClick={() => removeCenter(entry.center.id)} className="rounded-full p-1 text-slate-400 hover:bg-slate-100" title="Remove">
                            <X className="h-4 w-4" />
                          </button>
                        ) : null}
                      </div>
                      <button onClick={() => navigate(`/dashboard?apply=${entry.center.id}`)} className="btn-primary mt-2 px-3 py-1.5 text-xs">Apply</button>
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {ROWS.map((row) => (
                  <tr key={row.label} className="border-b border-slate-100 align-top">
                    <td className="bg-slate-50 p-3 text-xs font-semibold text-slate-600">{row.label}</td>
                    {data.centers.map((entry) => {
                      const isBest = row.best && data.best?.[row.best] === entry.center.id;
                      return (
                        <td key={entry.center.id} className={`p-3 ${isBest ? "bg-emerald-50 font-semibold text-emerald-800" : "text-slate-700"}`}>
                          {row.render(entry)}
                          {isBest ? <span className="ml-1 text-[10px] uppercase tracking-wide text-emerald-600">best</span> : null}
                        </td>
                      );
                    })}
                  </tr>
                ))}

                <tr>
                  <td colSpan={data.centers.length + 1} className="bg-slate-100 p-3 text-xs font-bold uppercase tracking-wide text-slate-600">
                    Nearest important places (distance from the center)
                  </td>
                </tr>
                {CATEGORY_ORDER.map((category) => {
                  const distances = data.centers.map((e) => e.nearest?.[category]?.distanceMeters).filter((d) => d !== undefined);
                  const shortest = distances.length > 1 ? Math.min(...distances) : null;
                  return (
                    <tr key={category} className="border-b border-slate-100 align-top">
                      <td className="bg-slate-50 p-3 text-xs font-semibold text-slate-600">
                        <span className="mr-2 inline-block h-2 w-2 rounded-full" style={{ backgroundColor: CATEGORY_STYLE[category].color }} />
                        {CATEGORY_STYLE[category].label}
                      </td>
                      {data.centers.map((entry) => {
                        const place = entry.nearest?.[category];
                        const isNearest = place && shortest !== null && place.distanceMeters === shortest;
                        return (
                          <td key={entry.center.id} className={`p-3 ${isNearest ? "bg-emerald-50 font-semibold text-emerald-800" : "text-slate-700"}`}>
                            {place ? (
                              <>
                                {formatDistance(place.distanceMeters)}
                                <span className="block text-[11px] font-normal text-slate-500">{place.name}</span>
                              </>
                            ) : entry.overallScore != null ? (
                              <span className="text-slate-400">Not found nearby</span>
                            ) : (
                              <span className="text-slate-300">-</span>
                            )}
                          </td>
                        );
                      })}
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {/* ---- final recommendation ---- */}
          {verdict && winner ? (
            <section className="mt-8 space-y-5">
              <div className="rounded-3xl border border-emerald-200 bg-gradient-to-br from-emerald-50 to-cyan-50 p-6">
                <p className="text-xs font-bold uppercase tracking-wide text-emerald-700">
                  {verdict.requirementBased ? "Best for your requirement" : "Best overall choice"}
                </p>
                <div className="mt-2 flex flex-wrap items-center gap-6">
                  <p className={`text-6xl font-black ${percentTone(winner.scorePercent)}`}>{winner.scorePercent}%</p>
                  <div className="min-w-0 flex-1">
                    <p className="text-2xl font-black text-slate-900">{winner.centerName}</p>
                    <p className="text-sm font-semibold text-slate-600">{winner.label}</p>
                  </div>
                  <button onClick={() => navigate(`/dashboard?apply=${winner.centerId}`)} className="btn-primary px-5 py-2.5">
                    Apply to this center
                  </button>
                </div>
                <p className="mt-3 text-sm text-slate-700">{verdict.summary}</p>
                {!verdict.requirementBased ? (
                  <p className="mt-2 text-xs text-slate-500">
                    This compares the centers with each other. Fill your requirement above to see how close each one is to what you need.
                  </p>
                ) : null}
              </div>

              <div className="grid gap-4 lg:grid-cols-2">
                {verdict.ranking.map((item, index) => (
                  <div key={item.centerId} className={`card space-y-4 p-5 ${index === 0 ? "ring-2 ring-emerald-400" : ""}`}>
                    <div className="flex items-start justify-between gap-3">
                      <div className="min-w-0">
                        <p className="text-xs font-semibold text-slate-400">#{index + 1}</p>
                        <p className="truncate text-lg font-black text-slate-900">{item.centerName}</p>
                        <p className="text-xs font-semibold text-slate-500">{item.label}</p>
                      </div>
                      <p className={`text-3xl font-black ${percentTone(item.scorePercent)}`}>{item.scorePercent}%</p>
                    </div>
                    <div className="h-2 overflow-hidden rounded-full bg-slate-100">
                      <div className={`h-full rounded-full ${barTone(item.scorePercent)}`} style={{ width: `${item.scorePercent}%` }} />
                    </div>

                    <div className="space-y-2">
                      {item.criteria.map((c) => (
                        <div key={c.key} className="text-xs">
                          <div className="flex justify-between text-slate-600">
                            <span className="font-semibold">{c.label}</span>
                            <span>{c.points} / {c.weight}</span>
                          </div>
                          <div className="mt-1 h-1.5 overflow-hidden rounded-full bg-slate-100">
                            <div className="h-full rounded-full bg-brand-500" style={{ width: `${(c.points / c.weight) * 100}%` }} />
                          </div>
                          <p className="mt-0.5 text-[11px] text-slate-400">{c.note}</p>
                        </div>
                      ))}
                    </div>

                    {item.strengths.length > 0 ? (
                      <ul className="space-y-1 text-xs text-emerald-700">
                        {item.strengths.map((s) => (
                          <li key={s} className="flex gap-1.5"><CheckCircle2 className="mt-0.5 h-3.5 w-3.5 shrink-0" />{s}</li>
                        ))}
                      </ul>
                    ) : null}
                    {item.gaps.length > 0 ? (
                      <ul className="space-y-1 text-xs text-rose-600">
                        {item.gaps.map((g) => (
                          <li key={g} className="flex gap-1.5"><X className="mt-0.5 h-3.5 w-3.5 shrink-0" />{g}</li>
                        ))}
                      </ul>
                    ) : null}
                  </div>
                ))}
              </div>

              <p className="text-xs text-slate-400">
                How the percentage is built (100% = perfect): price 20 · space and capacity 20 · facilities 20 · neighbourhood 25 · rating 15.
                Unknown information gets half points so it does not decide the winner.
              </p>
            </section>
          ) : null}
        </>
      ) : null}
    </DashboardLayout>
  );
}
