import { useEffect, useMemo, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Building2,
  FileText,
  Image,
  MapPin,
  Plus,
  ShieldCheck,
  Users,
  Wifi,
  X,
} from "lucide-react";
import { MapContainer, TileLayer, CircleMarker, useMap, useMapEvents } from "react-leaflet";
import "leaflet/dist/leaflet.css";
import api from "../services/api";
import { reverseGeocode, searchAddress } from "../services/geocode";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";
import CenterCard from "../components/CenterCard";
import CenterDetailsModal from "../components/CenterDetailsModal";
import { getId, formatNumber } from "../utils";

const emptyForm = {
  name: "",
  description: "",
  mainImage: "",
  galleryLinksText: "",
  address: "",
  latitude: "",
  longitude: "",
  ownerName: "",
  ownerEmail: "",
  ownerPhone: "",
  monthlyPrice: "",
  yearlyPrice: "",
  seatingCapacity: "",
  areaSquareFeet: "",
  duration: "",
  internetWiFi: true,
  meetingRooms: false,
  labsInfrastructure: false,
  verificationDocumentsText: "",
  amenityIds: [],
};

const listFromText = (text) =>
  text
    .split(/[\n,]/)
    .map((item) => item.trim())
    .filter(Boolean);

const toNumberOrNull = (value) => (value === "" ? null : Number(value));

/** Moves the map when the address text was located (not on every click, so clicking never "jumps"). */
function Recenter({ focus }) {
  const map = useMap();
  useEffect(() => {
    if (focus) map.setView([focus.lat, focus.lon], focus.zoom || 16);
  }, [map, focus]);
  return null;
}

function LocationPicker({ latitude, longitude, onChange, focus }) {
  const fallbackCenter = [22.5937, 78.9629];
  const hasPoint = latitude !== "" && longitude !== "";
  const center = hasPoint ? [Number(latitude), Number(longitude)] : fallbackCenter;

  function MapClickHandler() {
    useMapEvents({
      click(event) {
        onChange(event.latlng.lat, event.latlng.lng);
      },
    });

    return null;
  }

  return (
    <div className="space-y-3">
      <div className="overflow-hidden rounded-2xl border border-slate-200">
        <MapContainer center={center} zoom={hasPoint ? 16 : 5} scrollWheelZoom={true} className="h-72 w-full">
          <TileLayer
            attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
            url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
          />
          <MapClickHandler />
          <Recenter focus={focus} />
          {hasPoint ? (
            <CircleMarker center={[Number(latitude), Number(longitude)]} radius={10} pathOptions={{ color: "#0891b2", fillColor: "#0891b2", fillOpacity: 0.9 }} />
          ) : null}
        </MapContainer>
      </div>
      <p className="text-xs text-slate-500">
        Click on the map: the address with PIN code is filled automatically. Or type the address above: the pin is placed automatically.
      </p>
    </div>
  );
}

export default function PartnerCenters() {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [centers, setCenters] = useState([]);
  const [showForm, setShowForm] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [selectedCenterDetails, setSelectedCenterDetails] = useState(null);
  const [error, setError] = useState("");
  const [formData, setFormData] = useState(emptyForm);
  const [amenityOptions, setAmenityOptions] = useState([]);
  const [mapFocus, setMapFocus] = useState(null);
  const [geoStatus, setGeoStatus] = useState({ type: "", text: "" });
  const [pincode, setPincode] = useState("");
  const lastAutoAddress = useRef("");   // address text we wrote or already located: do not locate it again
  const geoSeq = useRef(0);             // only the newest lookup may change the form
  const [user, setUser] = useState(null);

  const tokenExists = useMemo(() => {
    const token = localStorage.getItem("partnerToken");
    return Boolean(token && token !== "null" && token !== "undefined");
  }, []);

  useEffect(() => {
    if (!tokenExists) {
      localStorage.removeItem("partnerToken");
      navigate("/partner/login");
      return;
    }

    loadData();
    api.get("/api/amenities").then((res) => setAmenityOptions(res.data || [])).catch(() => {});
  }, [navigate, tokenExists]);

  const loadData = async () => {
    try {
      setLoading(true);
      setError("");
      const [centersRes, userRes] = await Promise.all([
        api.get("/api/centers/partner"),
        api.get("/api/users/me"),
      ]);
      setCenters(centersRes.data.map(center => ({ ...center, id: getId(center) })));
      setUser(userRes.data);
    } catch (fetchError) {
      if (fetchError.response?.status === 400 || fetchError.response?.status === 401 || fetchError.response?.status === 403) {
        localStorage.removeItem("partnerToken");
        navigate("/partner/login");
        return;
      }
      setError(fetchError.response?.data || "Unable to load centers");
    } finally {
      setLoading(false);
    }
  };

  const loadCenters = loadData;

  const toggleAmenity = (id) =>
    setFormData((current) => ({
      ...current,
      amenityIds: current.amenityIds.includes(id) ? current.amenityIds.filter((x) => x !== id) : [...current.amenityIds, id],
    }));

  const hasFacility = (name) => amenityOptions.some((a) => a.name === name && formData.amenityIds.includes(a.id));

  const reloadFacilities = () =>
    api.get("/api/amenities").then((res) => setAmenityOptions(res.data || [])).catch(() => {});

  // ---- address <-> map ----
  const readableError = (err, fallback) => (typeof err.response?.data === "string" ? err.response.data : fallback);

  /** Map click: save the point and fetch its address (with PIN code). */
  const handleMapPick = async (lat, lng) => {
    const latitude = Number(lat.toFixed(6));
    const longitude = Number(lng.toFixed(6));
    setFormData((current) => ({ ...current, latitude: String(latitude), longitude: String(longitude) }));
    const seq = ++geoSeq.current;
    setGeoStatus({ type: "loading", text: "Finding the address for this spot..." });
    try {
      const result = await reverseGeocode(latitude, longitude);
      if (seq !== geoSeq.current) return;
      lastAutoAddress.current = result.address.trim();
      setPincode(result.pincode || "");
      setFormData((current) => ({ ...current, address: result.address }));
      setGeoStatus({
        type: "success",
        text: result.pincode
          ? `Address filled automatically (PIN code ${result.pincode}).`
          : "Address filled automatically, but no PIN code was found for this spot. Please add it.",
      });
    } catch (err) {
      if (seq !== geoSeq.current) return;
      setGeoStatus({ type: "error", text: readableError(err, "Could not fetch the address. Please type it.") });
    }
  };

  // Address typed: after a short pause, find it on the map and place the pin (the typed text is never rewritten)
  useEffect(() => {
    if (!showForm) return undefined;
    const address = formData.address.trim();
    if (address.length < 8 || address === lastAutoAddress.current) return undefined;

    const seq = ++geoSeq.current;
    const timer = setTimeout(async () => {
      setGeoStatus({ type: "loading", text: "Locating this address on the map..." });
      try {
        const results = await searchAddress(address);
        if (seq !== geoSeq.current) return;
        if (!results.length) {
          setGeoStatus({ type: "error", text: "This address was not found on the map. Add the area, city and PIN code, or click on the map." });
          return;
        }
        const best = results[0];
        lastAutoAddress.current = address;
        setPincode(best.pincode || ((address.match(/\b\d{6}\b/) || [""])[0]));
        setFormData((current) => ({ ...current, latitude: String(best.latitude), longitude: String(best.longitude) }));
        setMapFocus({ lat: best.latitude, lon: best.longitude, zoom: 16 });
        setGeoStatus({ type: "success", text: "Pin placed from the address. Click on the map to fine-tune it." });
      } catch (err) {
        if (seq !== geoSeq.current) return;
        setGeoStatus({ type: "error", text: readableError(err, "Could not locate the address. Click on the map instead.") });
      }
    }, 1200);
    return () => clearTimeout(timer);
  }, [formData.address, showForm]);

  const openCreateForm = () => {
    setEditingId(null);
    setFormData(emptyForm);
    lastAutoAddress.current = "";
    setMapFocus(null);
    setPincode("");
    setGeoStatus({ type: "", text: "" });
    setShowForm(true);
  };

  const openEditForm = (center) => {
    setEditingId(center.id);
    // the saved pin must not be moved by an automatic address lookup
    lastAutoAddress.current = (center.address || "").trim();
    setPincode(((center.address || "").match(/\b\d{6}\b/) || [""])[0]);
    setGeoStatus({ type: "", text: "" });
    setMapFocus(center.latitude != null && center.longitude != null
      ? { lat: Number(center.latitude), lon: Number(center.longitude), zoom: 16 } : null);
    setFormData({
      name: center.name || "",
      description: center.description || "",
        mainImage: center.mainImage || "",
        galleryLinksText: (center.images || []).join(", "),
      address: center.address || "",
      latitude: center.latitude ?? "",
      longitude: center.longitude ?? "",
      ownerName: center.ownerName || "",
      ownerEmail: center.ownerEmail || "",
      ownerPhone: center.ownerPhone || "",
      monthlyPrice: center.monthlyPrice ?? "",
      yearlyPrice: center.yearlyPrice ?? "",
      seatingCapacity: center.seatingCapacity ?? "",
      areaSquareFeet: center.areaSquareFeet ?? "",
      duration: center.duration || "",
      internetWiFi: Boolean(center.internetWiFi),
      meetingRooms: Boolean(center.meetingRooms),
      labsInfrastructure: Boolean(center.labsInfrastructure),
      verificationDocumentsText: (center.verificationDocuments || []).join(", "),
      amenityIds: (center.amenities || []).map((amenity) => amenity.id),

    });
    setShowForm(true);
  };

  const handleDeleteCenter = async (id) => {
    const shouldDelete = window.confirm("Delete this center?");
    if (!shouldDelete) {
      return;
    }

    try {
      await api.delete(`/api/centers/${id}`);
      setCenters((current) => current.filter((center) => center.id !== id));
    } catch (deleteError) {
      setError(deleteError.response?.data || "Unable to delete center");
    }
  };

  const handleFormChange = (event) => {
    const { name, value, type, checked } = event.target;
    setFormData((current) => ({
      ...current,
      [name]: type === "checkbox" ? checked : value,
    }));
  };

  const handleSubmitForm = async (event) => {
    event.preventDefault();

    const payload = {
      name: formData.name,
      description: formData.description,
      mainImage: formData.mainImage,
      images: listFromText(formData.galleryLinksText),
      address: formData.address,
      latitude: toNumberOrNull(formData.latitude),
      longitude: toNumberOrNull(formData.longitude),
      ownerName: formData.ownerName,
      ownerEmail: formData.ownerEmail,
      ownerPhone: formData.ownerPhone,
      monthlyPrice: toNumberOrNull(formData.monthlyPrice),
      yearlyPrice: toNumberOrNull(formData.yearlyPrice),
      seatingCapacity: toNumberOrNull(formData.seatingCapacity),
      areaSquareFeet: toNumberOrNull(formData.areaSquareFeet),
      duration: formData.duration,
      // the facility list is the source of truth (the backend derives the same flags)
      internetWiFi: amenityOptions.length > 0 ? hasFacility("High-speed Wi-Fi") : formData.internetWiFi,
      meetingRooms: amenityOptions.length > 0 ? hasFacility("Meeting Rooms") : formData.meetingRooms,
      labsInfrastructure: amenityOptions.length > 0 ? hasFacility("Labs & Prototyping") : formData.labsInfrastructure,
      verificationDocuments: listFromText(formData.verificationDocumentsText),
      // only sent when the facility list loaded, otherwise the backend keeps the existing facilities
      amenityIds: amenityOptions.length > 0 ? formData.amenityIds : undefined,
    };

    try {
      setSaving(true);
      setError("");

      const response = editingId
        ? await api.put(`/api/centers/${editingId}`, payload)
        : await api.post("/api/centers", payload);

      const savedCenter = { ...response.data, id: getId(response.data) };

      if (editingId) {
        setCenters((current) =>
          current.map((center) => (center.id === editingId ? savedCenter : center))
        );
      } else {
        setCenters((current) => [savedCenter, ...current]);
      }

      setShowForm(false);
      setFormData(emptyForm);
      setEditingId(null);
    } catch (saveError) {
      setError(saveError.response?.data || "Unable to save center");
    } finally {
      setSaving(false);
    }
  };

  const handleMainImageUpload = (event) => {
    const file = event.target.files?.[0];
    if (!file) {
      return;
    }

    const reader = new FileReader();
    reader.onload = () => {
      setFormData((current) => ({
        ...current,
        mainImage: String(reader.result || ""),
      }));
    };
    reader.readAsDataURL(file);
  };

  return (
    <DashboardLayout role="partner" user={user}>
      <PageHeader
        theme="partner"
        eyebrow="Partner Portal"
        title="My Centers"
        description="Add centers with the locked field structure. New records are created as Pending."
        actions={
          <button onClick={openCreateForm} className="btn-partner px-4 py-2">
            <Plus className="h-4 w-4" />
            Add Center
          </button>
        }
      />

      <div className="space-y-6">
            <div className="rounded-2xl border border-cyan-100 bg-cyan-50/80 p-4 text-sm text-slate-700">
              Partner adds a center. Status stays Pending. Admin approves it. Clients only see Approved + Available centers.
            </div>

            {error ? (
              <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
                {error}
              </div>
            ) : null}

            <div className="flex items-center justify-between gap-4 md:hidden">
              <div className="text-sm text-slate-600">
                Total Centers: <span className="font-semibold text-slate-900">{centers.length}</span>
              </div>
              <button
                onClick={openCreateForm}
                className="flex items-center gap-2 bg-cyan-600 hover:bg-cyan-700 text-white px-4 py-2 rounded-lg transition font-medium"
              >
                <Plus className="h-4 w-4" />
                Add Center
              </button>
            </div>

            {loading ? (
              <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-slate-500">
                Loading centers...
              </div>
            ) : centers.length === 0 ? (
              <div className="text-center py-12 bg-white border border-slate-200 rounded-2xl">
                <Building2 className="h-12 w-12 text-slate-300 mx-auto mb-4" />
                <p className="text-slate-700 font-medium">No centers yet</p>
                <p className="text-slate-500 text-sm mt-1">Create your first incubation center with the locked structure.</p>
              </div>
            ) : (
              <div className="grid grid-cols-1 xl:grid-cols-2 2xl:grid-cols-3 gap-4">
                {centers.map((center) => (
                  <CenterCard
                    key={center.id}
                    center={center}
                    onView={() => setSelectedCenterDetails(center)}
                    onEdit={() => openEditForm(center)}
                    onDelete={() => handleDeleteCenter(center.id)}
                  />
                ))}
              </div>
            )}
          </div>

      {selectedCenterDetails ? (
        <CenterDetailsModal center={selectedCenterDetails} onClose={() => setSelectedCenterDetails(null)} canRefreshLocality>
          <div className="space-y-4">
            <div className="grid grid-cols-2 gap-4">
              <div className="rounded-lg bg-cyan-50 p-4 border border-cyan-200">
                <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Status</p>
                <p className={`text-lg font-bold mt-2 ${selectedCenterDetails.status === "APPROVED" ? "text-emerald-600" : selectedCenterDetails.status === "REJECTED" ? "text-red-600" : "text-amber-600"}`}>
                  {selectedCenterDetails.status || "PENDING"}
                </p>
              </div>
              <div className="rounded-lg bg-slate-50 p-4">
                <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Availability</p>
                <p className={`text-lg font-bold mt-2 ${selectedCenterDetails.availabilityStatus === "OCCUPIED" ? "text-slate-600" : "text-cyan-600"}`}>
                  {selectedCenterDetails.availabilityStatus || "AVAILABLE"}
                </p>
              </div>
            </div>

            {(selectedCenterDetails.images || []).length > 0 && (
              <div className="rounded-2xl border border-slate-200 p-4">
                <h3 className="text-sm font-semibold text-slate-900 mb-3">Gallery</h3>
                <div className="flex flex-wrap gap-2">
                  {selectedCenterDetails.images.map((imageLink, index) => (
                    <a
                      key={`${selectedCenterDetails.id}-gallery-${index}`}
                      href={imageLink}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center gap-2 rounded-full border border-cyan-200 bg-cyan-50 px-3 py-2 text-sm font-medium text-cyan-700 hover:bg-cyan-100"
                    >
                      <Image className="h-4 w-4" />
                      View {index + 1}
                    </a>
                  ))}
                </div>
              </div>
            )}

            {(selectedCenterDetails.verificationDocuments || []).length > 0 && (
              <div className="rounded-2xl border border-slate-200 p-4">
                <h3 className="text-sm font-semibold text-slate-900 mb-3">Documents</h3>
                <div className="flex flex-wrap gap-2">
                  {selectedCenterDetails.verificationDocuments.map((doc, index) => (
                    <a
                      key={`${selectedCenterDetails.id}-doc-${index}`}
                      href={doc}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center gap-2 rounded-full border border-amber-200 bg-amber-50 px-3 py-2 text-sm font-medium text-amber-700 hover:bg-amber-100"
                    >
                      <FileText className="h-4 w-4" />
                      Doc {index + 1}
                    </a>
                  ))}
                </div>
              </div>
            )}
          </div>
        </CenterDetailsModal>
      ) : null}

      {showForm ? (
        <div className="fixed inset-0 z-50 bg-slate-950/70 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="w-full max-w-6xl max-h-[90vh] overflow-y-auto rounded-3xl bg-white shadow-2xl border border-slate-200">
            <div className="sticky top-0 bg-white border-b border-slate-200 px-6 py-4 flex items-center justify-between">
              <div>
                <h2 className="text-xl font-bold text-slate-900">
                  {editingId ? "Edit Center" : "Add New Center"}
                </h2>
                <p className="text-sm text-slate-500">
                  Fill the locked center structure. Status is set to Pending automatically.
                </p>
              </div>
              <button onClick={() => setShowForm(false)} className="rounded-full p-2 hover:bg-slate-100 text-slate-500">
                <X className="h-5 w-5" />
              </button>
            </div>

            <form onSubmit={handleSubmitForm} className="p-6 space-y-6">
              <section className="rounded-2xl border border-slate-200 p-5">
                <div className="flex items-center gap-2 mb-4 text-slate-900 font-semibold">
                  <Image className="h-4 w-4 text-cyan-600" /> Basic Info
                </div>
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <div className="md:col-span-2">
                    <label className="block text-sm font-medium text-slate-700 mb-1">Name</label>
                    <input name="name" value={formData.name} onChange={handleFormChange} required className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                  </div>
                  <div className="md:col-span-2">
                    <label className="block text-sm font-medium text-slate-700 mb-1">Description</label>
                    <textarea name="description" value={formData.description} onChange={handleFormChange} rows="4" className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                  </div>
                  <div className="md:col-span-2">
                    <label className="block text-sm font-medium text-slate-700 mb-1">Main Image Upload</label>
                    <input
                      type="file"
                      accept="image/*"
                      onChange={handleMainImageUpload}
                      className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none bg-white"
                    />
                    {formData.mainImage ? (
                      <div className="mt-3 overflow-hidden rounded-2xl border border-slate-200 bg-slate-100 aspect-[16/9]">
                        <img src={formData.mainImage} alt="Main preview" className="h-full w-full object-cover" loading="lazy" />
                      </div>
                    ) : null}
                  </div>
                  <div className="md:col-span-2">
                    <label className="block text-sm font-medium text-slate-700 mb-1">Gallery Links (Drive / image URLs)</label>
                    <textarea name="galleryLinksText" value={formData.galleryLinksText} onChange={handleFormChange} rows="3" placeholder="Paste drive links or image links separated by comma or new line" className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                  </div>
                </div>
              </section>

              <section className="rounded-2xl border border-slate-200 p-5">
                <div className="flex items-center gap-2 mb-4 text-slate-900 font-semibold">
                  <MapPin className="h-4 w-4 text-cyan-600" /> Location
                </div>
                <div className="grid grid-cols-1 gap-4">
                  <div className="md:col-span-3">
                    <label className="block text-sm font-medium text-slate-700 mb-1">Address (with PIN code)</label>
                    <input name="address" value={formData.address} onChange={handleFormChange} className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                    {pincode ? <p className="mt-1 text-xs font-semibold text-emerald-700">PIN code: {pincode}</p> : null}
                    {geoStatus.text ? (
                      <p className={`mt-1 text-xs ${geoStatus.type === "error" ? "text-rose-600" : geoStatus.type === "success" ? "text-emerald-700" : "text-slate-500"}`}>
                        {geoStatus.text}
                      </p>
                    ) : null}
                  </div>
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Select on Map</label>
                    <LocationPicker
                      latitude={formData.latitude}
                      longitude={formData.longitude}
                      focus={mapFocus}
                      onChange={handleMapPick}
                    />
                  </div>
                  <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                    <div>
                      <label className="block text-sm font-medium text-slate-700 mb-1">Latitude (auto)</label>
                      <input value={formData.latitude} readOnly className="w-full rounded-xl border border-slate-200 bg-slate-50 px-4 py-3 text-slate-500" />
                    </div>
                    <div>
                      <label className="block text-sm font-medium text-slate-700 mb-1">Longitude (auto)</label>
                      <input value={formData.longitude} readOnly className="w-full rounded-xl border border-slate-200 bg-slate-50 px-4 py-3 text-slate-500" />
                    </div>
                  </div>
                </div>
              </section>

              <section className="rounded-2xl border border-slate-200 p-5">
                <div className="flex items-center gap-2 mb-4 text-slate-900 font-semibold">
                  <Users className="h-4 w-4 text-cyan-600" /> Owner Info
                </div>
                <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Owner Name</label>
                    <input name="ownerName" value={formData.ownerName} onChange={handleFormChange} className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                  </div>
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Email</label>
                    <input type="email" name="ownerEmail" value={formData.ownerEmail} onChange={handleFormChange} className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                  </div>
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Phone</label>
                    <input name="ownerPhone" value={formData.ownerPhone} onChange={handleFormChange} className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                  </div>
                </div>
              </section>

              <section className="rounded-2xl border border-slate-200 p-5">
                <div className="flex items-center gap-2 mb-4 text-slate-900 font-semibold">
                  <FileText className="h-4 w-4 text-cyan-600" /> Pricing
                </div>
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Monthly Price</label>
                    <input type="number" step="any" name="monthlyPrice" value={formData.monthlyPrice} onChange={handleFormChange} className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                  </div>
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Yearly Price</label>
                    <input type="number" step="any" name="yearlyPrice" value={formData.yearlyPrice} onChange={handleFormChange} className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                  </div>
                </div>
              </section>

              <section className="rounded-2xl border border-slate-200 p-5">
                <div className="flex items-center gap-2 mb-4 text-slate-900 font-semibold">
                  <Building2 className="h-4 w-4 text-cyan-600" /> Space Details
                </div>
                <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Seating Capacity</label>
                    <input type="number" name="seatingCapacity" value={formData.seatingCapacity} onChange={handleFormChange} className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                  </div>
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Area (Square Feet)</label>
                    <input type="number" step="any" name="areaSquareFeet" value={formData.areaSquareFeet} onChange={handleFormChange} className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                  </div>
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Duration</label>
                    <input name="duration" value={formData.duration} onChange={handleFormChange} placeholder="Monthly / Quarterly / Yearly" className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                  </div>
                </div>
              </section>

              <section className="rounded-2xl border border-slate-200 p-5">
                <div className="flex items-center gap-2 mb-4 text-slate-900 font-semibold">
                  <Wifi className="h-4 w-4 text-cyan-600" /> Facilities
                </div>
                {amenityOptions.length === 0 ? (
                  <div className="flex items-center gap-3 text-sm text-slate-500">
                    <span>The facility list could not be loaded.</span>
                    <button type="button" onClick={reloadFacilities} className="font-semibold text-cyan-700 underline">Try again</button>
                  </div>
                ) : (
                  <>
                    <p className="mb-3 text-sm text-slate-600">Select every facility this center offers. Clients can filter and compare centers by these.</p>
                    <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
                      {[...amenityOptions]
                        .sort((x, y) => x.name.localeCompare(y.name))
                        .map((amenity) => (
                          <label key={amenity.id} className="flex items-center gap-3 rounded-xl border border-slate-300 px-4 py-3 text-sm">
                            <input
                              type="checkbox"
                              checked={formData.amenityIds.includes(amenity.id)}
                              onChange={() => toggleAmenity(amenity.id)}
                              className="h-4 w-4"
                            />
                            {amenity.name}
                          </label>
                        ))}
                    </div>
                  </>
                )}
              </section>

              <section className="rounded-2xl border border-slate-200 p-5">
                <div className="flex items-center gap-2 mb-4 text-slate-900 font-semibold">
                    <FileText className="h-4 w-4 text-cyan-600" /> Documents
                  </div>
                <div className="grid grid-cols-1 gap-4">
                  <div>
                    <label className="block text-sm font-medium text-slate-700 mb-1">Verification Documents</label>
                    <textarea name="verificationDocumentsText" value={formData.verificationDocumentsText} onChange={handleFormChange} rows="3" placeholder="Document URLs or names separated by comma or new line" className="w-full rounded-xl border border-slate-300 px-4 py-3 focus:border-cyan-600 focus:ring-2 focus:ring-cyan-600/20 outline-none" />
                  </div>
                </div>
              </section>

              <section className="rounded-2xl border border-dashed border-slate-300 p-5 bg-slate-50">
                <div className="flex items-center gap-2 mb-2 text-slate-900 font-semibold">
                  <ShieldCheck className="h-4 w-4 text-cyan-600" /> System Defaults
                </div>
                <p className="text-sm text-slate-600">
                  Status is created as <span className="font-semibold">Pending</span>. Availability is controlled by admin or later agreement, so new centers stay occupied until updated.
                </p>
              </section>

              <div className="flex flex-col sm:flex-row gap-3 justify-end pt-2">
                <button
                  type="button"
                  onClick={() => setShowForm(false)}
                  className="px-5 py-3 rounded-xl border border-slate-300 text-slate-700 hover:bg-slate-50 font-medium"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={saving}
                  className="px-5 py-3 rounded-xl bg-cyan-600 hover:bg-cyan-700 disabled:opacity-60 text-white font-medium"
                >
                  {saving ? "Saving..." : editingId ? "Update Center" : "Create Center"}
                </button>
              </div>
            </form>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}


