import { Link } from "react-router-dom";

const LEGAL_LINKS = [
  { label: "Privacy Policy", to: "/legal/privacy" },
  { label: "Security", to: "/legal/security" },
  { label: "Terms of Use", to: "/legal/terms" },
];

export default function Footer() {
  return (
    <footer className="shrink-0 border-t border-gray-200 bg-white px-4 md:px-6 py-3 flex flex-col sm:flex-row items-center justify-between gap-2 text-xs text-gray-500">
      <span>© {new Date().getFullYear()} GSTechSystem. All rights reserved.</span>
      <nav className="flex items-center gap-5">
        {LEGAL_LINKS.map((l) => (
          <Link key={l.to} to={l.to} className="text-blue-700 underline hover:text-blue-900">
            {l.label}
          </Link>
        ))}
      </nav>
    </footer>
  );
}
