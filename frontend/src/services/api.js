import axios from "axios";

// Backend URL: set VITE_API_URL in frontend/.env (see .env.example); defaults to local development.
const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || "http://localhost:8080",
});

api.interceptors.request.use((config) => {
  if (typeof window !== "undefined") {
    const partnerToken = localStorage.getItem("partnerToken");
    const token = localStorage.getItem("token");
    const pathname = window.location.pathname || "";
    let authToken = pathname.startsWith("/partner") ? partnerToken : token;

    if (!authToken || authToken === "null" || authToken === "undefined") {
      authToken = partnerToken || token;
    }

    if (authToken && authToken !== "null" && authToken !== "undefined" && authToken.trim() !== "") {
      config.headers = config.headers || {};
      config.headers.Authorization = `Bearer ${authToken.trim()}`;
    }
  }

  return config;
});

// The backend now answers errors as JSON: { success: false, message: "...", data: { field: "error" } }.
// Existing pages show `err.response.data` directly as text, so we flatten it to the message string
// and keep the full object on `error.apiError` (e.g. for per-field form errors).
api.interceptors.response.use(
  (response) => response,
  (error) => {
    const data = error?.response?.data;
    if (data && typeof data === "object" && !(data instanceof Blob)) {
      error.apiError = data;
      error.response.data = data.message || "Something went wrong. Please try again.";
    }
    return Promise.reject(error);
  }
);

export default api;
