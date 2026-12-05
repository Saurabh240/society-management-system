import { useParams, useNavigate, Navigate } from "react-router-dom";
import { ArrowLeft } from "lucide-react";
import Footer from "../layout/Footer";

// Replace the placeholder text below with the approved legal copy.
const PAGES = {
  privacy: {
    title: "Privacy Policy",
    sections: [
      ["Information we collect", "We collect the account, association, unit, owner and financial information you enter into the platform, together with basic usage data needed to operate and secure the service."],
      ["How we use it", "Your information is used only to provide and improve the service, to send the communications you request, and to meet legal obligations. We do not sell your data."],
      ["Your choices", "You can access, correct or request deletion of your data by contacting your account administrator or our support team."],
    ],
  },
  security: {
    title: "Security",
    sections: [
      ["Data protection", "Data is encrypted in transit, and each customer's data is isolated from every other customer's."],
      ["Access control", "Role-based access (Admin, Manager, Viewer) limits what each user can see and change, and sign-ins are protected with short-lived tokens."],
      ["Reporting an issue", "If you believe you have found a security problem, please contact support right away."],
    ],
  },
  terms: {
    title: "Terms of Use",
    sections: [
      ["Acceptance", "By using GSTechSystem you agree to these terms and to use the service only for lawful property-management purposes."],
      ["Your account", "You are responsible for keeping your credentials confidential and for the activity that happens under your account."],
      ["Service and billing", "Plans, unit limits and fees are described on the plan selection page. We may update the service and these terms with notice."],
    ],
  },
};

export default function LegalPage() {
  const { page } = useParams();
  const navigate = useNavigate();
  const content = PAGES[page];
  if (!content) return <Navigate to="/" replace />;

  return (
    <div className="min-h-screen flex flex-col bg-gray-50">
      <div className="flex-1 max-w-3xl w-full mx-auto p-6">
        <button
          onClick={() => (window.history.length > 1 ? navigate(-1) : navigate("/"))}
          className="flex items-center text-sm text-gray-500 hover:text-gray-700 mb-4"
        >
          <ArrowLeft size={16} className="mr-1" /> Back
        </button>
        <h1 className="text-2xl font-bold text-gray-900 mb-6">{content.title}</h1>
        <div className="bg-white border border-gray-200 rounded-xl shadow-sm p-6 space-y-6">
          {content.sections.map(([h, t]) => (
            <section key={h}>
              <h2 className="text-base font-semibold text-gray-800 mb-1">{h}</h2>
              <p className="text-sm text-gray-600 leading-relaxed">{t}</p>
            </section>
          ))}
        </div>
      </div>
      <Footer />
    </div>
  );
}
