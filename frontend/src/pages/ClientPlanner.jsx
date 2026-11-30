import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { CheckCircle2, Loader2, Square, Users, Wifi, Zap } from "lucide-react";
import api from "../services/api";
import { saveRequirement } from "../services/requirement";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";

const ANALYSIS_STEPS = [
  "Counting people and desks...",
  "Estimating space and furniture...",
  "Checking internet and power needs...",
  "Deciding backup and facilities...",
];

const WIFI_OPTIONS = [
  { value: "NORMAL", label: "Normal (email, browsing, chat)" },
  { value: "HEAVY", label: "Heavy (video calls, cloud tools, big files)" },
  { value: "SERVER", label: "Servers / hosting / CI builds / uploads" },
];

const EQUIPMENT_OPTIONS = [
  { value: "NONE", label: "Only laptops" },
  { value: "LIGHT", label: "Extra monitors, printers, small devices" },
  { value: "HEAVY", label: "Power-hungry equipment (3D printers, GPUs, machines)" },
];

const BACKUP_STYLE = {
  MUST_HAVE: { text: "MUST HAVE", cls: "bg-rose-100 text-rose-700" },
  RECOMMENDED: { text: "RECOMMENDED", cls: "bg-amber-100 text-amber-700" },
  OPTIONAL: { text: "OPTIONAL", cls: "bg-slate-100 text-slate-600" },
};

const inputClass = "w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm focus:border-brand-500 focus:outline-none";

function Stat({ icon: Icon, label, value, children }) {
  return (
    <div className="card p-4">
      <div className="mb-2 flex h-9 w-9 items-center justify-center rounded-xl bg-brand-50">
        <Icon className="h-5 w-5 text-brand-600" />
      </div>
      <p className="text-2xl font-black text-slate-900">{value}</p>
      <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
      <div className="mt-2 space-y-0.5 text-xs text-slate-500">{children}</div>
    </div>
  );
}

const verdict = (value) => (value === null || value === undefined ? "Unknown" : value ? "Fits" : "Does not fit");

export default function ClientPlanner() {
  const navigate = useNavigate();
  const [profile, setProfile] = useState(null);
  const [centers, setCenters] = useState([]);
  const [form, setForm] = useState({
    teams: "3",
    peoplePerTeam: "6",
    autoMeetingRooms: true,
    meetingRooms: "1",
    needLab: false,
    wifiUsage: "NORMAL",
    equipment: "NONE",
    needPowerBackup: false,
    access24x7: false,
    needParking: false,
    needCafeteria: false,
    monthlyBudget: "",
    centerId: "",
  });
  const [analysing, setAnalysing] = useState(false);
  const [stepIndex, setStepIndex] = useState(0);
  const [plan, setPlan] = useState(null);
  const [error, setError] = useState("");
  const [saved, setSaved] = useState(false);
  const timer = useRef(null);

  useEffect(() => {
    api.get("/api/users/me").then((res) => setProfile(res.data)).catch(() => navigate("/login"));
    api.get("/api/centers/approved").then((res) => setCenters(res.data || [])).catch(() => {});
    return () => clearInterval(timer.current);
  }, [navigate]);

  const set = (field, value) => setForm((current) => ({ ...current, [field]: value }));

  const calculate = async (event) => {
    event.preventDefault();
    const teams = Number(form.teams);
    const perTeam = Number(form.peoplePerTeam);
    if (!Number.isInteger(teams) || teams < 1 || teams > 50) return setError("Number of teams must be between 1 and 50.");
    if (!Number.isInteger(perTeam) || perTeam < 1 || perTeam > 200) return setError("People per team must be between 1 and 200.");
    if (teams * perTeam > 1000) return setError("Total people cannot be more than 1000.");
    if (!form.autoMeetingRooms) {
      const rooms = Number(form.meetingRooms);
      if (!Number.isInteger(rooms) || rooms < 0 || rooms > 20) return setError("Meeting rooms must be between 0 and 20.");
    }

    const payload = {
      teams,
      peoplePerTeam: perTeam,
      meetingRooms: form.autoMeetingRooms ? null : Number(form.meetingRooms),
      needLab: form.needLab,
      wifiUsage: form.wifiUsage,
      equipment: form.equipment,
      needPowerBackup: form.needPowerBackup,
      access24x7: form.access24x7,
      needParking: form.needParking,
      needCafeteria: form.needCafeteria,
      monthlyBudget: form.monthlyBudget === "" ? null : Number(form.monthlyBudget),
      centerId: form.centerId || null,
    };

    setError("");
    setSaved(false);
    setPlan(null);
    setAnalysing(true);
    setStepIndex(0);
    clearInterval(timer.current);
    timer.current = setInterval(() => setStepIndex((i) => Math.min(i + 1, ANALYSIS_STEPS.length - 1)), 500);

    try {
      // the request runs while the steps are shown; the short pause only makes the steps readable
      const [response] = await Promise.all([api.post("/api/planning/plan", payload), new Promise((resolve) => setTimeout(resolve, 2000))]);
      setPlan(response.data);
      saveRequirement({
        people: response.data.people,
        teams: response.data.teams,
        peoplePerTeam: response.data.peoplePerTeam,
        budget: payload.monthlyBudget,
        minArea: response.data.space.totalSqFt,
        facilities: response.data.requiredFacilities,
      });
      setSaved(true);
    } catch (err) {
      setError(typeof err.response?.data === "string" ? err.response.data : "Unable to calculate the plan.");
    } finally {
      clearInterval(timer.current);
      setAnalysing(false);
    }
  };

  const findCenters = () => {
    const query = new URLSearchParams();
    query.set("minCapacity", String(plan.people));
    if (plan.monthlyBudget) query.set("maxPrice", String(plan.monthlyBudget));
    if (plan.requiredFacilities.length) query.set("facilities", plan.requiredFacilities.join("|"));
    navigate(`/client/search?${query.toString()}`);
  };

  const backup = plan ? BACKUP_STYLE[plan.power.backupLevel] : null;

  return (
    <DashboardLayout role="client" user={profile}>
      <PageHeader
        theme="client"
        eyebrow="Client Portal"
        title="Resource Planner"
        description="Tell us what your startup needs. We work out space, furniture, internet, electricity, backup and the facilities to look for."
      />

      <form onSubmit={calculate} className="card mb-6 space-y-6 p-5">
        <div className="grid gap-4 md:grid-cols-3">
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">How many teams?</label>
            <input type="number" min="1" max="50" value={form.teams} onChange={(e) => set("teams", e.target.value)} className={inputClass} />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">People in each team</label>
            <input type="number" min="1" max="200" value={form.peoplePerTeam} onChange={(e) => set("peoplePerTeam", e.target.value)} className={inputClass} />
          </div>
          <div className="rounded-xl bg-slate-50 p-3 text-sm">
            <p className="text-xs font-semibold text-slate-600">Total people</p>
            <p className="text-2xl font-black text-slate-900">{(Number(form.teams) || 0) * (Number(form.peoplePerTeam) || 0)}</p>
          </div>
        </div>

        <div className="grid gap-4 md:grid-cols-3">
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Meeting rooms</label>
            <div className="flex items-center gap-3">
              <input type="number" min="0" max="20" disabled={form.autoMeetingRooms} value={form.meetingRooms}
                onChange={(e) => set("meetingRooms", e.target.value)} className={`${inputClass} disabled:bg-slate-100`} />
              <label className="flex shrink-0 items-center gap-2 text-xs text-slate-600">
                <input type="checkbox" checked={form.autoMeetingRooms} onChange={(e) => set("autoMeetingRooms", e.target.checked)} /> Suggest for me
              </label>
            </div>
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Internet use</label>
            <select value={form.wifiUsage} onChange={(e) => set("wifiUsage", e.target.value)} className={inputClass}>
              {WIFI_OPTIONS.map((o) => (<option key={o.value} value={o.value}>{o.label}</option>))}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Equipment you will run</label>
            <select value={form.equipment} onChange={(e) => set("equipment", e.target.value)} className={inputClass}>
              {EQUIPMENT_OPTIONS.map((o) => (<option key={o.value} value={o.value}>{o.label}</option>))}
            </select>
          </div>
        </div>

        <div>
          <p className="mb-2 text-xs font-semibold text-slate-600">Also needed</p>
          <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3 text-sm text-slate-700">
            {[
              ["needLab", "Lab / prototyping space"],
              ["needPowerBackup", "Power backup is a must"],
              ["access24x7", "24x7 access"],
              ["needParking", "Parking"],
              ["needCafeteria", "Cafeteria / pantry"],
            ].map(([key, label]) => (
              <label key={key} className="flex items-center gap-2 rounded-xl border border-slate-200 px-3 py-2">
                <input type="checkbox" checked={form[key]} onChange={(e) => set(key, e.target.checked)} /> {label}
              </label>
            ))}
          </div>
        </div>

        <div className="grid gap-4 md:grid-cols-2">
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Monthly budget in ₹ (optional)</label>
            <input type="number" min="0" value={form.monthlyBudget} onChange={(e) => set("monthlyBudget", e.target.value)} className={inputClass} placeholder="e.g. 50000" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Check against one center (optional)</label>
            <select value={form.centerId} onChange={(e) => set("centerId", e.target.value)} className={inputClass}>
              <option value="">No specific center</option>
              {centers.map((c) => (<option key={c.id} value={c.id}>{c.name}</option>))}
            </select>
          </div>
        </div>

        {error ? <div className="alert-error">{error}</div> : null}

        <button type="submit" disabled={analysing} className="btn-primary px-6 py-2.5">
          {analysing ? <Loader2 className="h-4 w-4 animate-spin" /> : null} Calculate my requirement
        </button>
      </form>

      {analysing ? (
        <div className="card mb-6 p-6">
          <div className="mb-3 flex items-center gap-3">
            <Loader2 className="h-5 w-5 animate-spin text-brand-600" />
            <p className="text-sm font-bold text-slate-900">Analysing your requirement...</p>
          </div>
          <ul className="space-y-1.5 text-sm">
            {ANALYSIS_STEPS.map((step, index) => (
              <li key={step} className={index <= stepIndex ? "text-slate-800" : "text-slate-300"}>
                {index < stepIndex ? "✓ " : index === stepIndex ? "• " : "  "}{step}
              </li>
            ))}
          </ul>
        </div>
      ) : null}

      {plan && !analysing ? (
        <div className="space-y-6">
          <div className="card flex flex-wrap items-center justify-between gap-4 p-5">
            <div>
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Your requirement</p>
              <p className="text-xl font-black text-slate-900">
                {plan.people} people <span className="text-sm font-semibold text-slate-500">({plan.teams} team{plan.teams > 1 ? "s" : ""} × {plan.peoplePerTeam})</span>
              </p>
            </div>
            <div className="flex flex-wrap gap-2">
              <button onClick={findCenters} className="btn-primary px-4 py-2 text-sm">Find matching centers</button>
              <button onClick={() => navigate("/client/search")} className="btn-secondary px-4 py-2 text-sm">Search &amp; compare</button>
            </div>
            {saved ? (
              <p className="flex w-full items-center gap-2 text-xs text-emerald-700">
                <CheckCircle2 className="h-4 w-4" /> Saved. The Compare page now scores every center against this requirement ("Best for you").
              </p>
            ) : null}
          </div>

          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <Stat icon={Square} label="Total space needed" value={`${plan.space.totalSqFt} sq ft`}>
              <p>Desks: {plan.space.workspaceSqFt} sq ft</p>
              {plan.space.meetingRoomsSqFt > 0 ? <p>Meeting rooms: {plan.space.meetingRoomsSqFt} sq ft</p> : null}
              {plan.space.labSqFt > 0 ? <p>Lab: {plan.space.labSqFt} sq ft</p> : null}
              {plan.space.pantrySqFt > 0 ? <p>Pantry: {plan.space.pantrySqFt} sq ft</p> : null}
              <p>Walkways: {plan.space.circulationSqFt} sq ft</p>
            </Stat>
            <Stat icon={Users} label="Chairs" value={plan.furniture.chairs}>
              <p>Tables: {plan.furniture.tables}</p>
              {plan.furniture.labBenches > 0 ? <p>Lab benches: {plan.furniture.labBenches}</p> : null}
            </Stat>
            <Stat icon={Wifi} label="Internet (minimum)" value={`${plan.internet.minMbps} Mbps`}>
              <p>Ask for about {plan.internet.recommendedMbps} Mbps</p>
              <p>{plan.internet.accessPoints} Wi-Fi access point(s)</p>
              {plan.internet.wiredPorts > 0 ? <p>{plan.internet.wiredPorts} wired LAN ports</p> : null}
            </Stat>
            <Stat icon={Zap} label="Electricity" value={`${plan.power.loadKw} kW`}>
              <p>{plan.power.sockets} sockets</p>
              <p>{plan.power.extensionBoards} extension boards</p>
            </Stat>
          </div>

          <div className="card space-y-2 p-5">
            <div className="flex flex-wrap items-center gap-3">
              <p className="text-sm font-bold text-slate-900">Power backup (UPS / generator)</p>
              <span className={`rounded-full px-3 py-1 text-xs font-bold ${backup.cls}`}>{backup.text}</span>
              <span className="text-sm font-semibold text-slate-700">at least {plan.power.backupKva} kVA</span>
            </div>
            <p className="text-sm text-slate-600">{plan.power.backupReason}</p>
          </div>

          <div className="grid gap-4 md:grid-cols-2">
            <div className="card p-5">
              <p className="mb-3 text-sm font-bold text-slate-900">Facilities your center should offer</p>
              <div className="flex flex-wrap gap-2">
                {plan.requiredFacilities.map((f) => (
                  <span key={f} className="rounded-full bg-emerald-50 px-3 py-1 text-xs font-semibold text-emerald-700">{f}</span>
                ))}
              </div>
              <div className="mt-4 grid grid-cols-2 gap-2 text-xs text-slate-600">
                <p>Meeting rooms: <strong>{plan.extras.meetingRooms}</strong></p>
                <p>Printers: <strong>{plan.extras.printers}</strong></p>
                {plan.extras.parkingSlots > 0 ? <p>Parking slots: <strong>{plan.extras.parkingSlots}</strong></p> : null}
                {plan.extras.cafeteriaSeats > 0 ? <p>Cafeteria seats: <strong>{plan.extras.cafeteriaSeats}</strong></p> : null}
              </div>
            </div>
            <div className="card p-5">
              <p className="mb-3 text-sm font-bold text-slate-900">Other important points</p>
              <ul className="list-disc space-y-1.5 pl-5 text-sm text-slate-700">
                {plan.tips.map((tip) => (<li key={tip}>{tip}</li>))}
              </ul>
            </div>
          </div>

          <div className="card p-5">
            <p className="mb-3 text-sm font-bold text-slate-900">Why these numbers</p>
            <ul className="list-disc space-y-1.5 pl-5 text-sm text-slate-700">
              {plan.explanations.map((line) => (<li key={line}>{line}</li>))}
            </ul>
            <p className="mt-3 text-xs text-slate-400">
              These are rule-of-thumb estimates. In the next phase a machine-learning model will refine them using many sample setups.
            </p>
          </div>

          {plan.centerFit ? (
            <div className="card p-5">
              <p className="mb-1 text-sm font-bold text-slate-900">How {plan.centerFit.centerName} matches</p>
              <p className="mb-3 text-xs text-slate-500">
                Seating: {verdict(plan.centerFit.fitsCapacity)} · Space: {verdict(plan.centerFit.fitsSpace)} · Budget: {verdict(plan.centerFit.fitsBudget)} · Facilities: {plan.centerFit.matchedFacilities}/{plan.requiredFacilities.length}
              </p>
              <ul className="list-disc space-y-1.5 pl-5 text-sm text-slate-700">
                {plan.centerFit.notes.map((note) => (<li key={note}>{note}</li>))}
              </ul>
            </div>
          ) : null}
        </div>
      ) : null}
    </DashboardLayout>
  );
}
