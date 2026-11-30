import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Save, User, Check, X, ZoomIn, ZoomOut } from "lucide-react";
import Cropper from "react-easy-crop";
import api from "../services/api";
import DashboardLayout from "../components/DashboardLayout";
import PageHeader from "../components/PageHeader";

export default function Profile() {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [formData, setFormData] = useState({
    name: "",
    email: "",
    password: "",
    role: "",
    status: true,
    createdAt: "",
    profilePicture: "",
    phone: "",
  });
  const [user, setUser] = useState(null);
  
  // Cropper state
  const [showCropper, setShowCropper] = useState(false);
  const [imageSrc, setImageSrc] = useState("");
  const [crop, setCrop] = useState({ x: 0, y: 0 });
  const [zoom, setZoom] = useState(1);
  const [croppedAreaPixels, setCroppedAreaPixels] = useState(null);
  
  // Preview modal state
  const [showPreview, setShowPreview] = useState(false);

  // Get role from pathname
  const role = useMemo(() => {
    const path = window.location.pathname;
    if (path.startsWith("/partner")) return "partner";
    if (path.startsWith("/admin")) return "admin";
    return "client";
  }, []);

  const tokenKey = useMemo(() => {
    if (role === "partner") return "partnerToken";
    return "token";
  }, [role]);

  const tokenExists = useMemo(() => Boolean(localStorage.getItem(tokenKey)), [tokenKey]);

  const theme = useMemo(() => {
    if (role === "partner") return "partner";
    if (role === "admin") return "admin";
    return "client";
  }, [role]);

  const eyebrow = useMemo(() => {
    if (role === "partner") return "Partner Portal";
    if (role === "admin") return "Admin Panel";
    return "Client Portal";
  }, [role]);

  const dashboardPath = useMemo(() => {
    if (role === "partner") return "/partner-dashboard";
    if (role === "admin") return "/admin/dashboard";
    return "/dashboard";
  }, [role]);

  useEffect(() => {
    if (!tokenExists) {
      navigate(role === "partner" ? "/partner/login" : role === "admin" ? "/admin/login" : "/login");
      return;
    }
    loadProfile();
  }, [navigate, tokenExists, role]);

  const loadProfile = async () => {
    try {
      setLoading(true);
      setError("");
      const response = await api.get("/api/users/me");
      const profile = response.data;
      setUser(profile);
      setFormData({
        name: profile.name || "",
        email: profile.email || "",
        password: "",
        role: profile.role || "",
        status: Boolean(profile.status),
        createdAt: profile.createdAt || "",
        profilePicture: profile.profilePicture || "",
        phone: profile.phone || "",
      });
    } catch (err) {
      setError(err.response?.data || "Unable to load profile");
    } finally {
      setLoading(false);
    }
  };

  const handleChange = (event) => {
    const { name, value } = event.target;
    setFormData((current) => ({ ...current, [name]: value }));
  };

  const handleImageChange = (event) => {
    const file = event.target.files[0];
    if (file) {
      // Reset cropper state before opening
      setCrop({ x: 0, y: 0 });
      setZoom(1);
      setCroppedAreaPixels(null);
      
      const reader = new FileReader();
      reader.onloadend = () => {
        setImageSrc(reader.result);
        setShowCropper(true);
      };
      reader.readAsDataURL(file);
      // Reset the file input to allow re-uploading the same file again
      event.target.value = '';
    }
  };

  const createImage = (url) =>
    new Promise((resolve, reject) => {
      const image = new Image();
      image.addEventListener("load", () => resolve(image));
      image.addEventListener("error", (error) => reject(error));
      image.setAttribute("crossOrigin", "anonymous");
      image.src = url;
    });

  const getCroppedImg = async (imageSrc, pixelCrop, rotation = 0) => {
    const image = await createImage(imageSrc);
    const canvas = document.createElement("canvas");
    const ctx = canvas.getContext("2d");

    // Limit maximum profile picture size to 512x512 for better performance
    const MAX_SIZE = 512;
    const originalSize = Math.max(pixelCrop.width, pixelCrop.height);
    const scale = Math.min(MAX_SIZE / originalSize, 1); // Don't scale up, only down
    const finalSize = Math.round(originalSize * scale);

    canvas.width = finalSize;
    canvas.height = finalSize;

    // Draw circle
    ctx.beginPath();
    ctx.arc(finalSize / 2, finalSize / 2, finalSize / 2, 0, 2 * Math.PI);
    ctx.closePath();
    ctx.clip();

    // Calculate scaled coordinates
    const scaledWidth = pixelCrop.width * scale;
    const scaledHeight = pixelCrop.height * scale;
    const x = (finalSize - scaledWidth) / 2;
    const y = (finalSize - scaledHeight) / 2;

    // Draw image with proper scaling
    ctx.drawImage(
      image,
      pixelCrop.x,
      pixelCrop.y,
      pixelCrop.width,
      pixelCrop.height,
      x,
      y,
      scaledWidth,
      scaledHeight
    );

    return new Promise((resolve) => {
      canvas.toBlob(
        (blob) => {
          const reader = new FileReader();
          reader.onloadend = () => resolve(reader.result);
          reader.readAsDataURL(blob);
        },
        "image/png", // Use PNG for transparency
        0.9 // Compression quality (0-1, 1 is best)
      );
    });
  };

  const onCropComplete = (croppedArea, croppedAreaPixels) => {
    setCroppedAreaPixels(croppedAreaPixels);
  };

  const applyCrop = async () => {
    try {
      if (croppedAreaPixels) {
        const croppedImage = await getCroppedImg(imageSrc, croppedAreaPixels);
        setFormData((current) => ({ ...current, profilePicture: croppedImage }));
      }
      setShowCropper(false);
      setImageSrc("");
      setCrop({ x: 0, y: 0 });
      setZoom(1);
      setCroppedAreaPixels(null);
    } catch (e) {
      console.error(e);
    }
  };

  const closeCropper = () => {
    setShowCropper(false);
    setImageSrc("");
    setCrop({ x: 0, y: 0 });
    setZoom(1);
    setCroppedAreaPixels(null);
  };

  const handleSave = async (event) => {
    event.preventDefault();
    try {
      setSaving(true);
      setError("");
      const updateData = {
        name: formData.name,
        email: formData.email,
        phone: formData.phone,
        profilePicture: formData.profilePicture,
      };
      if (formData.password) {
        updateData.password = formData.password;
      }
      // Update local state first for instant feedback
      setUser(prev => ({
        ...prev,
        name: formData.name,
        email: formData.email,
        phone: formData.phone,
        profilePicture: formData.profilePicture,
      }));
      // Then send to API
      await api.put("/api/users/me", updateData);
      // Clear password field only
      setFormData((current) => ({ ...current, password: "" }));
    } catch (err) {
      setError(err.response?.data || "Unable to save profile");
      // Reload profile if save fails to revert to old data
      await loadProfile();
    } finally {
      setSaving(false);
    }
  };

  return (
    <DashboardLayout role={role} user={user} adminActive={role === "admin" ? "dashboard" : undefined}>
      <PageHeader
        theme={theme}
        eyebrow={eyebrow}
        title={role === "admin" ? "Admin Profile" : "My Profile"}
        description={role === "admin" ? "View admin account information." : "View and update your account information."}
        actions={
          <button onClick={() => navigate(dashboardPath)} className="btn-secondary px-4 py-2">
            Back to Dashboard
          </button>
        }
      />

      {error ? <div className="alert-error mb-4">{error}</div> : null}

      <div className="card max-w-3xl space-y-4 p-6">
        {loading ? (
          <p className="text-slate-500">Loading profile...</p>
        ) : role === "admin" ? (
          <>
            <div className="flex items-center gap-4 mb-4">
              <div className="h-20 w-20 rounded-full bg-slate-200 flex items-center justify-center overflow-hidden">
                <User className="h-10 w-10 text-slate-500" />
              </div>
              <div>
                <h2 className="text-xl font-bold text-slate-900">Super Admin</h2>
                <p className="text-sm text-slate-500">{formData.email}</p>
              </div>
            </div>

            <div className="grid md:grid-cols-2 gap-4">
              <div>
                <label className="text-sm font-medium text-slate-700">Name</label>
                <input value={formData.name} readOnly className="input-field mt-1 bg-slate-50" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Email</label>
                <input type="email" value={formData.email} readOnly className="input-field mt-1 bg-slate-50" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Role</label>
                <input value={formData.role} readOnly className="mt-1 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-slate-500" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Status</label>
                <input value={formData.status ? "Active" : "Inactive"} readOnly className="mt-1 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-slate-500" />
              </div>
            </div>

            <div>
              <label className="text-sm font-medium text-slate-700">Created At</label>
              <input value={formData.createdAt ? new Date(formData.createdAt).toLocaleString() : "-"} readOnly className="mt-1 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-slate-500" />
            </div>
          </>
        ) : (
          <form onSubmit={handleSave} className="space-y-4">
            <div className="flex items-center gap-4 mb-4">
              <div className="relative">
                <div 
                  className="h-20 w-20 rounded-full bg-slate-200 flex items-center justify-center overflow-hidden border-2 border-slate-300 cursor-pointer hover:opacity-90 transition-opacity"
                  onClick={() => formData.profilePicture && setShowPreview(true)}
                >
                  {formData.profilePicture ? (
                    <img src={formData.profilePicture} alt={formData.name} className="h-full w-full object-cover" loading="lazy" />
                  ) : (
                    <User className="h-10 w-10 text-slate-500" />
                  )}
                </div>
                <label className="absolute bottom-0 right-0 bg-brand-600 text-white p-1 rounded-full cursor-pointer hover:bg-brand-700 shadow-lg">
                  <svg xmlns="http://www.w3.org/2000/svg" className="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M3 9a2 2 0 012-2h.93a2 2 0 001.664-.89l.812-1.22A2 2 0 0110.07 4h3.86a2 2 0 011.664.89l.812-1.22A2 2 0 0018.07 7H19a2 2 0 012 2v9a2 2 0 01-2 2H5a2 2 0 01-2-2V9z" />
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M15 13a3 3 0 11-6 0a3 3 0 016 0z" />
                  </svg>
                  <input type="file" accept="image/*" className="hidden" onChange={handleImageChange} />
                </label>
              </div>
              <div>
                <h2 className="text-xl font-bold text-slate-900">{formData.name}</h2>
                <p className="text-sm text-slate-500">{formData.email}</p>
              </div>
            </div>

            <div className="grid md:grid-cols-2 gap-4">
              <div>
                <label className="text-sm font-medium text-slate-700">Name</label>
                <input name="name" value={formData.name} onChange={handleChange} className="input-field mt-1" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Email</label>
                <input type="email" name="email" value={formData.email} onChange={handleChange} className="input-field mt-1" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Phone (optional)</label>
                <input name="phone" value={formData.phone} onChange={handleChange} className="input-field mt-1" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Role</label>
                <input value={formData.role} readOnly className="mt-1 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-slate-500" />
              </div>
              <div>
                <label className="text-sm font-medium text-slate-700">Status</label>
                <input value={formData.status ? "Active" : "Inactive"} readOnly className="mt-1 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-slate-500" />
              </div>
            </div>

            <div>
              <label className="text-sm font-medium text-slate-700">New Password (optional)</label>
              <input type="password" name="password" value={formData.password} onChange={handleChange} className="input-field mt-1" placeholder="Leave blank to keep current password" />
            </div>

            <div>
              <label className="text-sm font-medium text-slate-700">Created At</label>
              <input value={formData.createdAt ? new Date(formData.createdAt).toLocaleString() : "-"} readOnly className="mt-1 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-slate-500" />
            </div>

            <div className="flex gap-3 pt-2">
              <button type="submit" disabled={saving} className="btn-primary disabled:opacity-60">
                <Save className="h-4 w-4" />
                {saving ? "Saving..." : "Save Profile"}
              </button>
            </div>
          </form>
        )}
      </div>

      {/* Cropper Modal */}
      {showCropper && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 backdrop-blur-sm p-4">
          <div className="bg-white rounded-2xl shadow-2xl w-full max-w-lg overflow-hidden">
            <div className="p-4 border-b border-slate-200 flex items-center justify-between">
              <h3 className="text-lg font-bold text-slate-900">Adjust Profile Picture</h3>
              <button onClick={closeCropper} className="p-2 rounded-lg hover:bg-slate-100">
                <X className="h-5 w-5 text-slate-600" />
              </button>
            </div>
            <div className="relative h-80 bg-slate-100">
              <Cropper
                image={imageSrc}
                crop={crop}
                zoom={zoom}
                aspect={1}
                cropShape="round"
                showGrid={false}
                onCropChange={setCrop}
                onCropComplete={onCropComplete}
                onZoomChange={setZoom}
              />
            </div>
            <div className="p-4 border-t border-slate-200 space-y-4">
              {/* Zoom Controls */}
              <div className="flex items-center gap-3">
                <ZoomOut className="h-5 w-5 text-slate-500" />
                <input
                  type="range"
                  min={1}
                  max={3}
                  step={0.1}
                  value={zoom}
                  onChange={(e) => setZoom(parseFloat(e.target.value))}
                  className="flex-1 h-2 bg-slate-200 rounded-lg appearance-none cursor-pointer accent-brand-600"
                />
                <ZoomIn className="h-5 w-5 text-slate-500" />
              </div>
              {/* Action Buttons */}
              <div className="flex gap-3">
                <button
                  onClick={closeCropper}
                  className="flex-1 btn-secondary"
                >
                  Cancel
                </button>
                <button
                  onClick={applyCrop}
                  className="flex-1 btn-primary"
                >
                  <Check className="h-4 w-4" />
                  Apply
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Profile Picture Preview Modal */}
      {showPreview && formData.profilePicture && (
        <div 
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 backdrop-blur-sm p-4"
          onClick={() => setShowPreview(false)}
        >
          <div className="relative max-w-4xl max-h-full">
            <button 
              onClick={() => setShowPreview(false)}
              className="absolute -top-12 right-0 text-white hover:text-gray-300 transition-colors"
            >
              <X className="h-8 w-8" />
            </button>
            <img 
              src={formData.profilePicture} 
              alt={formData.name} 
              className="max-w-full max-h-[80vh] rounded-2xl shadow-2xl"
              onClick={(e) => e.stopPropagation()}
            />
          </div>
        </div>
      )}
    </DashboardLayout>
  );
}
