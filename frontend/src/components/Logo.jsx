export default function Logo({ className = "h-11 w-11", showBackground = true }) {
  return (
    <div
      className={`relative flex shrink-0 items-center justify-center ${showBackground ? "rounded-2xl bg-gradient-to-br from-brand-500 via-brand-600 to-emerald-700 shadow-md shadow-brand-500/25" : ""} ${className}`}
      aria-hidden="true"
    >
      <svg
        viewBox="0 0 48 48"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        className="h-[62%] w-[62%]"
      >
        <path
          d="M8 38V18L24 8L40 18V38H8Z"
          stroke="white"
          strokeWidth="2.5"
          strokeLinejoin="round"
        />
        <path
          d="M18 38V26H30V38"
          stroke="white"
          strokeWidth="2.5"
          strokeLinejoin="round"
        />
        <path
          d="M16 22H32"
          stroke="rgba(255,255,255,0.75)"
          strokeWidth="2"
          strokeLinecap="round"
        />
        <circle cx="24" cy="16" r="2.5" fill="#a7f3d0" />
      </svg>
    </div>
  );
}
