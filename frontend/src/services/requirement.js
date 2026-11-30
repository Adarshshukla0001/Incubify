// The client's requirement is produced by the Resource Planner and reused by Search and Compare.
const KEY = "incubifyRequirement";

export function saveRequirement(requirement) {
  try {
    localStorage.setItem(KEY, JSON.stringify({ ...requirement, savedAt: Date.now() }));
  } catch {
    /* storage can be blocked; the planner still works without it */
  }
}

export function loadRequirement() {
  try {
    const raw = localStorage.getItem(KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function clearRequirement() {
  try {
    localStorage.removeItem(KEY);
  } catch {
    /* ignore */
  }
}
