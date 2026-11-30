import api from "./api";

/**
 * Downloads a protected file (the API needs the JWT header, so a plain <a href> would not work).
 * Throws an Error whose message can be shown to the user.
 */
export async function downloadFile(url, fallbackName = "download") {
  let response;
  try {
    response = await api.get(url, { responseType: "blob" });
  } catch (error) {
    // with responseType "blob" an error body arrives as a Blob, so read the JSON message out of it
    const body = error?.response?.data;
    if (body instanceof Blob) {
      let message = "Download failed";
      try {
        const parsed = JSON.parse(await body.text());
        message = parsed.message || message;
      } catch {
        /* keep the generic message */
      }
      throw new Error(message);
    }
    throw new Error(typeof body === "string" ? body : "Download failed");
  }

  const disposition = response.headers?.["content-disposition"] || "";
  const match = disposition.match(/filename\*?=(?:UTF-8'')?"?([^";]+)"?/i);
  const fileName = match ? decodeURIComponent(match[1]) : fallbackName;

  const href = window.URL.createObjectURL(new Blob([response.data], { type: response.data.type || "application/pdf" }));
  const link = document.createElement("a");
  link.href = href;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.URL.revokeObjectURL(href);
}
