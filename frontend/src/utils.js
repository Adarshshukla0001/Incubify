
export function getId(obj) {
  return obj?.id || obj?._id;
}

export function formatNumber(num) {
  if (num == null) return "-";
  const n = Number(num);
  if (isNaN(n)) return "-";
  return n.toLocaleString();
}
