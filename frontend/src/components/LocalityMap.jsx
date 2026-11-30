import { useEffect } from "react";
import L from "leaflet";
import { CircleMarker, MapContainer, TileLayer, Tooltip, useMap } from "react-leaflet";
import "leaflet/dist/leaflet.css";

export const CATEGORY_STYLE = {
  AIRPORT: { color: "#0ea5e9", label: "Airport" },
  RAILWAY_STATION: { color: "#4f46e5", label: "Railway station" },
  METRO: { color: "#7c3aed", label: "Metro station" },
  BUS_STOP: { color: "#f59e0b", label: "Bus stop / station" },
  HOSPITAL: { color: "#ef4444", label: "Hospital" },
  BANK: { color: "#059669", label: "Bank" },
  ATM: { color: "#10b981", label: "ATM" },
  BUSINESS_CENTER: { color: "#0f766e", label: "Business / coworking center" },
  POLICE_STATION: { color: "#1d4ed8", label: "Police station" },
  HOTEL: { color: "#db2777", label: "Hotel" },
  CAFE: { color: "#92400e", label: "Cafe" },
  PARKING: { color: "#64748b", label: "Parking" },
};

/** The fixed order in which the nearest places are always listed. */
export const CATEGORY_ORDER = Object.keys(CATEGORY_STYLE);

const FIT_RADIUS_METERS = 3000; // far places (airport, distant stations) must not zoom the map out too much

/** Zooms the map so the center and the nearby places are all visible. */
function FitToPlaces({ center, places }) {
  const map = useMap();
  useEffect(() => {
    const points = [center, ...places.filter((p) => p.distanceMeters <= FIT_RADIUS_METERS).map((p) => [p.latitude, p.longitude])];
    if (points.length > 1) {
      map.fitBounds(L.latLngBounds(points), { padding: [30, 30], maxZoom: 16 });
    } else {
      map.setView(center, 15);
    }
  }, [map, center, places]);
  return null;
}

export function formatDistance(meters) {
  if (meters === null || meters === undefined) return "-";
  if (meters < 1000) return `${meters} m`;
  return meters < 100000 ? `${(meters / 1000).toFixed(1)} km` : `${Math.round(meters / 1000)} km`;
}

/** OpenStreetMap (Leaflet) map: the center in green, nearby places as colored dots. */
export default function LocalityMap({ latitude, longitude, centerName, places = [] }) {
  const center = [Number(latitude), Number(longitude)];
  const usedCategories = [...new Set(places.map((p) => p.category))];

  return (
    <div className="space-y-2">
      <div className="overflow-hidden rounded-2xl border border-slate-200">
        <MapContainer center={center} zoom={14} scrollWheelZoom={false} className="h-80 w-full">
          <TileLayer
            attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
            url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
          />
          <FitToPlaces center={center} places={places} />

          {places.map((place, index) => {
            const style = CATEGORY_STYLE[place.category] || { color: "#475569", label: place.category };
            return (
              <CircleMarker
                key={`${place.category}-${index}`}
                center={[place.latitude, place.longitude]}
                radius={7}
                pathOptions={{ color: "#ffffff", weight: 2, fillColor: style.color, fillOpacity: 0.95 }}
              >
                <Tooltip>
                  <strong>{place.name}</strong>
                  <br />
                  {style.label} · {formatDistance(place.distanceMeters)}
                </Tooltip>
              </CircleMarker>
            );
          })}

          <CircleMarker center={center} radius={11} pathOptions={{ color: "#064e3b", weight: 3, fillColor: "#10b981", fillOpacity: 1 }}>
            <Tooltip permanent direction="top" offset={[0, -10]}>
              {centerName || "This center"}
            </Tooltip>
          </CircleMarker>
        </MapContainer>
      </div>

      {usedCategories.length > 0 ? (
        <div className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-slate-600">
          {usedCategories.map((category) => {
            const style = CATEGORY_STYLE[category] || { color: "#475569", label: category };
            return (
              <span key={category} className="inline-flex items-center gap-1.5">
                <span className="h-2.5 w-2.5 rounded-full" style={{ backgroundColor: style.color }} />
                {style.label}
              </span>
            );
          })}
        </div>
      ) : null}
    </div>
  );
}
