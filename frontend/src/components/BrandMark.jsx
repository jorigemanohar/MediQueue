import { useId } from 'react';

export default function BrandMark() {
  const gradientId = useId();
  return (
    <svg className="brand-mark" viewBox="0 0 32 32" aria-hidden="true" focusable="false">
      <rect width="32" height="32" rx="9" fill={`url(#${gradientId})`} />
      <path d="M14 8h4v6h6v4h-6v6h-4v-6H8v-4h6V8z" fill="#ffffff" />
      <defs>
        <linearGradient id={gradientId} x1="0" y1="0" x2="32" y2="32" gradientUnits="userSpaceOnUse">
          <stop stopColor="#1D6FE0" />
          <stop offset="1" stopColor="#0FB5A5" />
        </linearGradient>
      </defs>
    </svg>
  );
}
