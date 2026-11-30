import api from "./api";

/** Map point -> address with PIN code (partner/admin only; the backend calls OpenStreetMap Nominatim). */
export async function reverseGeocode(latitude, longitude) {
  const response = await api.get("/api/geocode/reverse", { params: { lat: latitude, lon: longitude } });
  return response.data;
}

/** Typed address -> up to 5 positions on the map, best match first. */
export async function searchAddress(text) {
  const response = await api.get("/api/geocode/search", { params: { q: text } });
  return response.data;
}
