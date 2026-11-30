
import { X, MapPin, Wifi, Building2, Users } from "lucide-react";
import LocalityPanel from "./LocalityPanel";

function formatMoney(value) {
  if (value === null || value === undefined || value === "") {
    return "-";
  }
  const num = Number(value);
  if (isNaN(num)) {
    return "-";
  }
  return `₹${num.toLocaleString("en-IN")}`;
}

export default function CenterDetailsModal({ center, onClose, children, canRefreshLocality = false }) {
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 p-4 backdrop-blur-sm">
      <div className="w-full max-w-4xl max-h-[90vh] overflow-y-auto rounded-3xl bg-white shadow-2xl border border-slate-200">
        <div className="sticky top-0 flex items-center justify-between border-b border-slate-200 bg-white px-6 py-4">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.2em] text-emerald-600">Center details</p>
            <h2 className="text-2xl font-black text-slate-900">{center.name}</h2>
          </div>
          <button onClick={onClose} className="rounded-full p-2 text-slate-500 hover:bg-slate-100">
            <X className="h-6 w-6" />
          </button>
        </div>

        <div className="grid gap-6 p-6 lg:grid-cols-[1.15fr_0.85fr]">
          <div className="space-y-5">
            <div className="overflow-hidden rounded-2xl border border-slate-200 bg-slate-100 aspect-[16/9]">
              {center.mainImage ? (
                  <img src={center.mainImage} alt={center.name} className="h-full w-full object-cover" loading="lazy" />
                ) : (
                <div className="flex h-full items-center justify-center text-slate-400">No image available</div>
              )}
            </div>

            <div>
              <h3 className="text-lg font-bold text-slate-900">About the center</h3>
              <p className="mt-2 text-sm leading-6 text-slate-600">{center.description || "No description provided."}</p>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="rounded-2xl bg-slate-50 p-4">
                <p className="text-xs text-slate-500">Monthly Price</p>
                <p className="mt-1 text-xl font-black text-slate-900">{formatMoney(center.monthlyPrice)}</p>
              </div>
              <div className="rounded-2xl bg-slate-50 p-4">
                <p className="text-xs text-slate-500">Yearly Price</p>
                <p className="mt-1 text-xl font-black text-slate-900">{formatMoney(center.yearlyPrice)}</p>
              </div>
              <div className="rounded-2xl bg-slate-50 p-4">
                <p className="text-xs text-slate-500">Seating Capacity</p>
                <p className="mt-1 text-xl font-black text-slate-900">{center.seatingCapacity ?? "-"}</p>
              </div>
              <div className="rounded-2xl bg-slate-50 p-4">
                <p className="text-xs text-slate-500">Area</p>
                <p className="mt-1 text-xl font-black text-slate-900">{center.areaSquareFeet ?? "-"} sq ft</p>
              </div>
            </div>
          </div>

          <div className="space-y-5">
            <div className="rounded-2xl border border-slate-200 p-4">
              <p className="text-xs text-slate-500">Address</p>
              <p className="mt-1 font-semibold text-slate-900">{center.address || "-"}</p>
              <p className="mt-3 text-xs text-slate-500">Owner</p>
              <p className="mt-1 font-semibold text-slate-900">{center.ownerName || "-"}</p>
              <p className="text-sm text-slate-600">{center.ownerEmail || "-"}</p>
            </div>

            <div className="rounded-2xl border border-slate-200 p-4">
              <p className="text-sm font-bold text-slate-900">Facilities</p>
              <div className="mt-3 flex flex-wrap gap-2 text-xs">
                {!(center.amenities || []).length && center.internetWiFi ? <span className="rounded-full bg-cyan-50 px-3 py-1 font-semibold text-cyan-700">WiFi</span> : null}
                {!(center.amenities || []).length && center.meetingRooms ? <span className="rounded-full bg-cyan-50 px-3 py-1 font-semibold text-cyan-700">Meeting Rooms</span> : null}
                {!(center.amenities || []).length && center.labsInfrastructure ? <span className="rounded-full bg-cyan-50 px-3 py-1 font-semibold text-cyan-700">Labs Infrastructure</span> : null}
                {(center.amenities || []).map((amenity) => (
                  <span key={amenity.id} className="rounded-full bg-emerald-50 px-3 py-1 font-semibold text-emerald-700">{amenity.name}</span>
                ))}
                {!center.internetWiFi && !center.meetingRooms && !center.labsInfrastructure && !(center.amenities || []).length ? (
                  <span className="text-sm text-slate-500">No facility details added.</span>
                ) : null}
              </div>
            </div>

            {children}
          </div>
        </div>

        {center.status === "APPROVED" ? (
          <div className="px-6 pb-6">
            <LocalityPanel centerId={center.id} latitude={center.latitude} longitude={center.longitude} centerName={center.name} canRefresh={canRefreshLocality} />
          </div>
        ) : null}
      </div>
    </div>
  );
}
