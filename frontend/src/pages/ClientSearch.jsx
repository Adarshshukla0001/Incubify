import { useCallback, useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { Loader2, ListChecks, Search, SlidersHorizontal, X } from "lucide-react";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";
import CenterCard from "../components/CenterCard";
import CenterDetailsModal from "../components/CenterDetailsModal";

const PAGE_SIZE = 9;
const MAX_COMPARE = 4;

const emptyFilters = {
  q: "",
  location: "",
  minPrice: "",
  maxPrice: "",
  minCapacity: "",
  minRating: "",
  wifi: false,
  meetingRooms: false,
  labs: false,
  amenityIds: [],
  startDate: "",
  months: "3",
  availableOnly: true,
  sort: "relevance",
};

const SORT_OPTIONS = [
  { value: "relevance", label: "Best match" },
  { value: "rating", label: "Highest rated" },
  { value: "price_asc", label: "Price: low to high" },
  { value: "price_desc", label: "Price: high to low" },
  { value: "capacity", label: "Largest capacity" },
  { value: "newest", label: "Newest" },
];

/** Builds the query string; amenityIds is repeated (amenityIds=a&amenityIds=b) as the backend expects. */
function buildQuery(filters, page) {
  const params = new URLSearchParams();
  const add = (key, value) => {
    if (value !== "" && value !== null && value !== undefined) params.append(key, value);
  };
  add("q", filters.q.trim());
  add("location", filters.location.trim());
  add("minPrice", filters.minPrice);
  add("maxPrice", filters.maxPrice);
  add("minCapacity", filters.minCapacity);
  add("minRating", filters.minRating);
  if (filters.wifi) params.append("wifi", "true");
  if (filters.meetingRooms) params.append("meetingRooms", "true");
  if (filters.labs) params.append("labs", "true");
  filters.amenityIds.forEach((id) => params.append("amenityIds", id));
  if (filters.startDate) {
    params.append("startDate", filters.startDate);
    params.append("months", filters.months || "1");
  } else if (filters.availableOnly) {
    params.append("availableOnly", "true");
  }
  params.append("sort", filters.sort);
  params.append("page", String(page));
  params.append("size", String(PAGE_SIZE));
  return params.toString();
}

export default function ClientSearch() {
  const navigate = useNavigate();
  const [urlParams] = useSearchParams();
  const [profile, setProfile] = useState(null);
  const [amenities, setAmenities] = useState([]);
  const [draft, setDraft] = useState(emptyFilters);
  const [applied, setApplied] = useState(emptyFilters);
  const [page, setPage] = useState(0);
  const [result, setResult] = useState({ content: [], totalElements: 0, totalPages: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [compare, setCompare] = useState([]);
  const [activeCenter, setActiveCenter] = useState(null);
  const [showFilters, setShowFilters] = useState(false);

  // who is logged in + the list of facilities (once)
  useEffect(() => {
    const init = async () => {
      try {
        const me = await api.get("/api/users/me");
        setProfile(me.data);
      } catch {
        navigate("/login");
        return;
      }
      let list = [];
      try {
        const res = await api.get("/api/amenities");
        list = res.data || [];
        setAmenities(list);
      } catch {
        /* filters still work without the facility list */
      }
      // filters sent by the Resource Planner: ?minCapacity=18&maxPrice=50000&facilities=High-speed Wi-Fi|Parking
      const minCapacity = urlParams.get("minCapacity");
      const maxPrice = urlParams.get("maxPrice");
      const names = (urlParams.get("facilities") || "").split("|").filter(Boolean);
      if (minCapacity || maxPrice || names.length) {
        const fromPlanner = {
          ...emptyFilters,
          minCapacity: minCapacity || "",
          maxPrice: maxPrice || "",
          amenityIds: list.filter((a) => names.includes(a.name)).map((a) => a.id),
        };
        setDraft(fromPlanner);
        setApplied(fromPlanner);
      }
    };
    init();
  }, [navigate]);

  const runSearch = useCallback(async () => {
    try {
      setLoading(true);
      setError("");
      const res = await api.get(`/api/centers/search?${buildQuery(applied, page)}`);
      setResult(res.data);
    } catch (err) {
      setError(typeof err.response?.data === "string" ? err.response.data : "Unable to search centers right now.");
    } finally {
      setLoading(false);
    }
  }, [applied, page]);

  useEffect(() => {
    runSearch();
  }, [runSearch]);

  const setField = (field, value) => setDraft((current) => ({ ...current, [field]: value }));

  const toggleAmenity = (id) =>
    setDraft((current) => ({
      ...current,
      amenityIds: current.amenityIds.includes(id) ? current.amenityIds.filter((x) => x !== id) : [...current.amenityIds, id],
    }));

  const applyFilters = (event) => {
    event?.preventDefault();
    setPage(0);
    setApplied(draft);
    setShowFilters(false);
  };

  const resetFilters = () => {
    setDraft(emptyFilters);
    setApplied(emptyFilters);
    setPage(0);
  };

  const changeSort = (value) => {
    const next = { ...applied, sort: value };
    setDraft((current) => ({ ...current, sort: value }));
    setApplied(next);
    setPage(0);
  };

  const toggleCompare = (center) =>
    setCompare((current) => {
      if (current.some((c) => c.id === center.id)) return current.filter((c) => c.id !== center.id);
      if (current.length >= MAX_COMPARE) return current;
      return [...current, { id: center.id, name: center.name }];
    });

  const isCompared = (id) => compare.some((c) => c.id === id);
  const today = new Date().toISOString().slice(0, 10);

  const input = "w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none";

  const filterPanel = (
    <form onSubmit={applyFilters} className="card space-y-4 p-5">
      <div>
        <label className="mb-1 block text-xs font-semibold text-slate-600">Search</label>
        <input className={input} placeholder="Name, area or keyword" value={draft.q} onChange={(e) => setField("q", e.target.value)} />
      </div>
      <div>
        <label className="mb-1 block text-xs font-semibold text-slate-600">Location (city / area)</label>
        <input className={input} placeholder="e.g. Pune" value={draft.location} onChange={(e) => setField("location", e.target.value)} />
      </div>
      <div className="grid grid-cols-2 gap-3">
        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-600">Min price (₹/month)</label>
          <input type="number" min="0" className={input} value={draft.minPrice} onChange={(e) => setField("minPrice", e.target.value)} />
        </div>
        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-600">Max price (₹/month)</label>
          <input type="number" min="0" className={input} value={draft.maxPrice} onChange={(e) => setField("maxPrice", e.target.value)} />
        </div>
      </div>
      <div className="grid grid-cols-2 gap-3">
        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-600">Min capacity</label>
          <input type="number" min="1" className={input} value={draft.minCapacity} onChange={(e) => setField("minCapacity", e.target.value)} />
        </div>
        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-600">Min rating</label>
          <select className={input} value={draft.minRating} onChange={(e) => setField("minRating", e.target.value)}>
            <option value="">Any</option>
            <option value="3">3+ stars</option>
            <option value="4">4+ stars</option>
            <option value="4.5">4.5+ stars</option>
          </select>
        </div>
      </div>

      <div>
        <p className="mb-2 text-xs font-semibold text-slate-600">Facilities (must have all)</p>
        <div className="space-y-1.5 text-sm text-slate-700">
          {[...amenities].sort((a, b) => a.name.localeCompare(b.name)).map((amenity) => (
            <label key={amenity.id} className="flex items-center gap-2">
              <input type="checkbox" checked={draft.amenityIds.includes(amenity.id)} onChange={() => toggleAmenity(amenity.id)} /> {amenity.name}
            </label>
          ))}
        </div>
      </div>

      <div className="rounded-xl bg-slate-50 p-3">
        <p className="mb-2 text-xs font-semibold text-slate-600">Free for my dates (optional)</p>
        <div className="grid grid-cols-2 gap-3">
          <input type="date" min={today} className={input} value={draft.startDate} onChange={(e) => setField("startDate", e.target.value)} />
          <select className={input} value={draft.months} onChange={(e) => setField("months", e.target.value)} disabled={!draft.startDate}>
            {[1, 3, 6, 12].map((m) => (
              <option key={m} value={m}>{m} month{m > 1 ? "s" : ""}</option>
            ))}
          </select>
        </div>
        {!draft.startDate ? (
          <label className="mt-2 flex items-center gap-2 text-sm text-slate-700">
            <input type="checkbox" checked={draft.availableOnly} onChange={(e) => setField("availableOnly", e.target.checked)} /> Only centers available now
          </label>
        ) : null}
      </div>

      <div className="flex gap-2">
        <button type="submit" className="btn-primary flex-1 px-4 py-2">
          <Search className="h-4 w-4" /> Apply filters
        </button>
        <button type="button" onClick={resetFilters} className="btn-secondary px-4 py-2">Reset</button>
      </div>
    </form>
  );

  return (
    <DashboardLayout role="client" user={profile}>
      <PageHeader
        theme="client"
        eyebrow="Client Portal"
        title="Search & Compare Centers"
        description="Filter by location, price, capacity, facilities, rating and your dates, then compare up to four centers."
        actions={
          <button onClick={() => navigate("/client/planner")} className="btn-secondary px-4 py-2">
            Resource planner
          </button>
        }
      />

      <div className="grid gap-6 lg:grid-cols-[320px_1fr]">
        <div className="hidden lg:block">{filterPanel}</div>

        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm text-slate-600">
              {loading ? "Searching..." : `${result.totalElements} center${result.totalElements === 1 ? "" : "s"} found`}
            </p>
            <div className="flex items-center gap-2">
              <button onClick={() => setShowFilters(true)} className="btn-secondary px-3 py-2 text-sm lg:hidden">
                <SlidersHorizontal className="h-4 w-4" /> Filters
              </button>
              <select
                className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                value={applied.sort}
                onChange={(e) => changeSort(e.target.value)}
              >
                {SORT_OPTIONS.map((option) => (
                  <option key={option.value} value={option.value}>{option.label}</option>
                ))}
              </select>
            </div>
          </div>

          {error ? <div className="alert-error">{error}</div> : null}

          {loading ? (
            <div className="flex items-center justify-center py-20">
              <Loader2 className="h-8 w-8 animate-spin text-emerald-600" />
            </div>
          ) : result.content.length === 0 ? (
            <div className="card p-10 text-center text-sm text-slate-500">No centers match these filters. Try widening your search.</div>
          ) : (
            <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
              {result.content.map((center) => (
                <div key={center.id}>
                  <CenterCard center={center} onView={() => setActiveCenter(center)} />
                  <label className="mt-2 flex items-center gap-2 px-1 text-xs font-semibold text-slate-600">
                    <input
                      type="checkbox"
                      checked={isCompared(center.id)}
                      disabled={!isCompared(center.id) && compare.length >= MAX_COMPARE}
                      onChange={() => toggleCompare(center)}
                    />
                    Add to compare
                  </label>
                </div>
              ))}
            </div>
          )}

          {result.totalPages > 1 ? (
            <div className="flex items-center justify-center gap-3 pt-2">
              <button onClick={() => setPage((p) => Math.max(0, p - 1))} disabled={page === 0 || loading} className="btn-secondary px-4 py-2 text-sm disabled:opacity-50">
                Previous
              </button>
              <span className="text-sm text-slate-600">Page {page + 1} of {result.totalPages}</span>
              <button onClick={() => setPage((p) => p + 1)} disabled={page + 1 >= result.totalPages || loading} className="btn-secondary px-4 py-2 text-sm disabled:opacity-50">
                Next
              </button>
            </div>
          ) : null}
        </div>
      </div>

      {showFilters ? (
        <div className="fixed inset-0 z-40 overflow-y-auto bg-slate-950/60 p-4 lg:hidden">
          <div className="mx-auto max-w-md">
            <div className="mb-2 flex justify-end">
              <button onClick={() => setShowFilters(false)} className="rounded-full bg-white p-2"><X className="h-5 w-5" /></button>
            </div>
            {filterPanel}
          </div>
        </div>
      ) : null}

      {compare.length > 0 ? (
        <div className="fixed bottom-4 left-1/2 z-30 flex w-[calc(100%-2rem)] max-w-xl -translate-x-1/2 items-center justify-between gap-3 rounded-2xl border border-slate-200 bg-white p-3 shadow-xl">
          <div className="min-w-0 text-sm">
            <p className="font-bold text-slate-900">{compare.length} selected (max {MAX_COMPARE})</p>
            <p className="truncate text-xs text-slate-500">{compare.map((c) => c.name).join(", ")}</p>
          </div>
          <div className="flex shrink-0 gap-2">
            <button onClick={() => setCompare([])} className="btn-secondary px-3 py-2 text-sm">Clear</button>
            <button
              onClick={() => navigate(`/client/compare?ids=${compare.map((c) => c.id).join(",")}`)}
              disabled={compare.length < 2}
              className="btn-primary px-3 py-2 text-sm disabled:opacity-50"
            >
              <ListChecks className="h-4 w-4" /> Compare
            </button>
          </div>
        </div>
      ) : null}

      {activeCenter ? (
        <CenterDetailsModal center={activeCenter} onClose={() => setActiveCenter(null)}>
          <div className="flex flex-col gap-2">
            <button onClick={() => navigate(`/dashboard?apply=${activeCenter.id}`)} className="btn-primary px-4 py-2">
              Apply for this center
            </button>
            <button
              onClick={() => toggleCompare(activeCenter)}
              disabled={!isCompared(activeCenter.id) && compare.length >= MAX_COMPARE}
              className="btn-secondary px-4 py-2 disabled:opacity-50"
            >
              {isCompared(activeCenter.id) ? "Remove from compare" : "Add to compare"}
            </button>
          </div>
        </CenterDetailsModal>
      ) : null}
    </DashboardLayout>
  );
}
