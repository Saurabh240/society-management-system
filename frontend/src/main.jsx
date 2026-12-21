import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import "./index.css";
import App from "./App.jsx";
import { toast } from "react-toastify";

// Identical messages shown at the same time collapse into one toast.
const rawError = toast.error.bind(toast);
toast.error = (content, options) =>
  rawError(content, typeof content === "string" && !options?.toastId ? { ...options, toastId: content } : options);

createRoot(document.getElementById("root")).render(
  <StrictMode>
    <BrowserRouter>
      <App />
    </BrowserRouter>
  </StrictMode>
);

