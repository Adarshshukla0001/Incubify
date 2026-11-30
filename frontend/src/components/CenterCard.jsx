
import { MapPin, Star, Wifi, Building2, Users } from "lucide-react";
import { formatNumber } from "../utils";

export default function CenterCard({
  center,
  onView,
  onEdit,
  onDelete,
  showActions = true,
}) {
  return (
    <div className="bg-white rounded-xl border border-slate-200 p-4 shadow-sm hover:shadow-md transition">
      <div className="flex items-start justify-between gap-3 mb-3">
        <div className="flex-1 min-w-0">
          <h3 className="text-base font-bold text-slate-900 truncate">
            {center.name}
          </h3>
          <div className="flex items-center gap-1 text-slate-600 text-xs mt-1">
            <MapPin className="h-3 w-3 flex-shrink-0" />
            <span className="truncate">{center.address}</span>
          </div>
          <p className="text-xs text-slate-600 mt-2 line-clamp-2">
            {center.description || "No description added yet."}
          </p>
        </div>
        <div className="flex flex-col items-end gap-1 flex-shrink-0">
          <span
            className={`px-2 py-0.5 rounded-full text-xs font-semibold whitespace-nowrap ${
              center.status === "APPROVED"
                ? "bg-emerald-100 text-emerald-700"
                : center.status === "REJECTED"
                ? "bg-red-100 text-red-700"
                : "bg-amber-100 text-amber-700"
            }`}
          >
            {center.status || "PENDING"}
          </span>
          <span
            className={`px-2 py-0.5 rounded-full text-xs font-semibold whitespace-nowrap ${
              center.availabilityStatus === "OCCUPIED"
                ? "bg-slate-100 text-slate-700"
                : "bg-cyan-100 text-cyan-700"
            }`}
          >
            {center.availabilityStatus || "AVAILABLE"}
          </span>
        </div>
      </div>

      <div className="mb-3 overflow-hidden rounded-lg bg-slate-100 aspect-[16/9] border border-slate-200">
        {center.mainImage ? (
          <img
            src={center.mainImage}
            alt={center.name}
            className="h-full w-full object-cover"
            loading="lazy"
          />
        ) : (
          <div className="flex h-full items-center justify-center text-slate-400 text-xs">
            No image
          </div>
        )}
      </div>

      <div className="grid grid-cols-3 gap-2 mb-3 pb-3 border-b border-slate-200">
        <div>
          <p className="text-xs text-slate-500 uppercase tracking-wide font-semibold">
            Price
          </p>
          <p className="text-sm font-bold text-slate-900">
            {formatNumber(center.monthlyPrice)}
          </p>
        </div>
        <div>
          <p className="text-xs text-slate-500 uppercase tracking-wide font-semibold">
            Area
          </p>
          <p className="text-sm font-bold text-slate-900">
            {formatNumber(center.areaSquareFeet)} sq ft
          </p>
        </div>
        <div className="flex items-center gap-1">
          <Star className="h-3 w-3 text-amber-500" />
          <p className="text-sm font-bold text-slate-900">
            {center.rating ?? 0}
          </p>
        </div>
      </div>

      <div className="flex gap-1">
        {showActions && onView && (
          <button
            onClick={onView}
            className="flex-1 bg-cyan-50 hover:bg-cyan-100 text-cyan-600 px-3 py-2 rounded-lg text-xs font-medium transition"
          >
            View
          </button>
        )}
        {showActions && onEdit && (
          <button
            onClick={onEdit}
            className="flex-1 bg-blue-50 hover:bg-blue-100 text-blue-600 px-3 py-2 rounded-lg text-xs font-medium transition"
          >
            Edit
          </button>
        )}
        {showActions && onDelete && (
          <button
            onClick={onDelete}
            className="flex-1 bg-red-50 hover:bg-red-100 text-red-600 px-3 py-2 rounded-lg text-xs font-medium transition"
          >
            Delete
          </button>
        )}
      </div>
    </div>
  );
}
