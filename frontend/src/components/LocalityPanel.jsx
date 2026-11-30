import { useState } from "react";
import { Loader2, MapPin, RefreshCw } from "lucide-react";
import api from "../services/api";
import LocalityMap, { CATEGORY_ORDER, CATEGORY_STYLE, formatDistance } from "./LocalityMap";

function ScoreBadge({ label, hint, value }) {
  const score = value === null || value === undefined ? null : Number(value);
  const tone =
    score === null ? "bg-slate-100 text-slate-500" : score >= 7 ? "bg-emerald-100 text-emerald-700" : score >= 4 ? "bg-amber-100 text-amber-700" : "bg-rose-100 text-rose-700";
  return (
    <div className={`rounded-2xl px-4 py-3 text-center ${tone}`} title={hint}>
      <p className="text-2xl font-black">{score === null ? "-" : score.toFixed(1)}</p>
      <p className="text-[11px] font-semibold uppercase tracking-wide">{label} / 10</p>
    </div>
  );
}

/**
 * "Neighbourhood" section of a center. It always lists the NEAREST airport, railway station, metro, bus stop,
 * hospital, bank, ATM, business center ... however far away (the server widens its search up to 250 km).
 * The first search for a center can take a while; the result is then saved and opens instantly.
 * canRefresh = partners/admins may force a new search.
 */
export default function LocalityPanel({ centerId, latitude, longitude, centerName, canRefresh = false }) {
  const [loading, setLoading] = useState(false);
  const [data, setData] = useState(null);
  const [error, setError] = useState("");
  const [health, setHealth] = useState(null);

  const call = async (request) => {
    try {
      setLoading(true);
      setError("");
      const response = await request();
      setData(response.data);
    } catch (err) {
      setError(typeof err.response?.data === "string" ? err.response.data : "Could not load the neighbourhood.");
    } finally {
      setLoading(false);
    }
  };

  // partner/admin: which map services can the server reach right now?
  const diagnose = async () => {
    try {
      setLoading(true);
      setError("");
      const response = await api.get("/api/locality-intelligence/diagnose");
      setHealth(response.data);
    } catch (err) {
      setError(typeof err.response?.data === "string" ? err.response.data : "Could not check the map services.");
    } finally {
      setLoading(false);
    }
  };

  const load = () => call(() => api.get(`/api/locality-intelligence/center/${centerId}`));
  const refresh = () => call(() => api.post(`/api/locality-intelligence/center/${centerId}/refresh`));

  const hasLocation = latitude !== null && latitude !== undefined && longitude !== null && longitude !== undefined;
  if (!hasLocation) {
    return null;
  }

  const places = data?.places || [];
  const nearest = data?.nearest || {};
  const limits = data?.searchLimitsKm || {};
  const showResults = data && (data.status === "OK" || data.status === "STALE");

  return (
    <div className="rounded-2xl border border-slate-200 p-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <p className="text-sm font-bold text-slate-900">Neighbourhood &amp; map</p>
          <p className="text-xs text-slate-500">Nearest airport, railway, metro, bus, hospital, bank, ATM, business center and more.</p>
        </div>
        <div className="flex gap-2">
          {!data ? (
            <button onClick={load} disabled={loading} className="btn-primary px-4 py-2 text-sm">
              {loading ? <Loader2 className="h-4 w-4 animate-spin" /> : <MapPin className="h-4 w-4" />}
              {loading ? "Searching the map (first time takes a little while)..." : "Show neighbourhood"}
            </button>
          ) : null}
          {data && canRefresh ? (
            <button onClick={refresh} disabled={loading} className="btn-secondary px-3 py-2 text-xs">
              {loading ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <RefreshCw className="h-3.5 w-3.5" />} Refresh from map
            </button>
          ) : null}
        </div>
      </div>

      {error ? <div className="alert-error mt-3">{error}</div> : null}

      {data?.status === "NO_LOCATION" ? <p className="mt-3 text-sm text-slate-500">{data.message || "This center has no map location yet."}</p> : null}

      {data?.status === "UNAVAILABLE" ? (
        <div className="mt-3 space-y-2 rounded-xl bg-amber-50 p-3 text-sm text-amber-800">
          <p>Nearby places could not be loaded right now. Please try again in a few minutes.</p>
          {data.message ? <p className="text-xs opacity-80">Reason: {data.message}</p> : null}
          <div className="flex flex-wrap gap-4">
            <button onClick={load} disabled={loading} className="inline-flex items-center gap-1 text-xs font-semibold underline">
              <RefreshCw className="h-3.5 w-3.5" /> Try again
            </button>
            {canRefresh ? (
              <button onClick={diagnose} disabled={loading} className="inline-flex items-center gap-1 text-xs font-semibold underline">
                Check map services
              </button>
            ) : null}
          </div>
          {health ? (
            <ul className="space-y-1 rounded-lg bg-white/60 p-2 text-xs">
              {health.map((h) => (
                <li key={h.url} className={h.ok ? "text-emerald-700" : "text-rose-700"}>
                  {h.ok ? "✓" : "✗"} {h.name} · {h.millis} ms · {h.detail}
                </li>
              ))}
              <li className="text-slate-500">If every line fails, this computer has no internet access to the map services (try another network).</li>
            </ul>
          ) : null}
        </div>
      ) : null}

      {data?.status === "STALE" ? (
        <p className="mt-3 rounded-xl bg-amber-50 p-3 text-xs text-amber-800">
          Showing saved data (last updated {data.fetchedAt ? new Date(data.fetchedAt).toLocaleDateString() : "earlier"}) because the map service did not answer.
        </p>
      ) : null}

      {data?.status === "OK" && data.message ? <p className="mt-3 rounded-xl bg-amber-50 p-3 text-xs text-amber-800">{data.message}</p> : null}

      {showResults ? (
        <div className="mt-4 space-y-4">
          <div className="grid grid-cols-3 gap-3">
            <ScoreBadge label="Connectivity" hint="Bus, metro, railway and airport access" value={data.connectivityScore} />
            <ScoreBadge label="Facilities" hint="Hospital, bank, ATM, business center, police, hotel, cafe, parking" value={data.infrastructureScore} />
            <ScoreBadge label="Overall" hint="Average of the two scores" value={data.overallScore} />
          </div>

          <LocalityMap latitude={latitude} longitude={longitude} centerName={centerName} places={places} />
          <p className="text-[11px] text-slate-400">Places that are far away are listed below but may be outside the map view.</p>

          <div className="grid gap-2 sm:grid-cols-2">
            {CATEGORY_ORDER.map((category) => {
              const place = nearest[category];
              const style = CATEGORY_STYLE[category];
              return (
                <div key={category} className="flex items-center justify-between gap-3 rounded-xl bg-slate-50 px-3 py-2 text-sm">
                  <span className="flex min-w-0 items-center gap-2">
                    <span className="h-2.5 w-2.5 shrink-0 rounded-full" style={{ backgroundColor: style.color }} />
                    <span className="truncate">
                      <span className="font-semibold text-slate-900">{style.label}</span>
                      {place ? <span className="text-slate-500"> · {place.name}</span> : null}
                    </span>
                  </span>
                  {place ? (
                    <span className="shrink-0 font-semibold text-slate-700">{formatDistance(place.distanceMeters)}</span>
                  ) : (
                    <span className="shrink-0 text-xs text-slate-400">Not found within {limits[category] ?? "?"} km</span>
                  )}
                </div>
              );
            })}
          </div>
          <p className="text-[11px] text-slate-400">{data.attribution}</p>
        </div>
      ) : null}
    </div>
  );
}
