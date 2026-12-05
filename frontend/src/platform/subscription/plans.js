// Plan catalogue shown to users. Prices (per unit / month, USD) come from the backend;
// the numbers below are only the fallback while they load.
export const TRIAL_DAYS = 30;

export const PLAN_FEATURES = {
  FREE: [
    "15 units included - free",
    "All HOA community accounting & maintenance",
    "Financial & community reporting",
    "No credit card required",
  ],
  BASIC: [
    "Full community accounting & maintenance",
    "Financial & community reporting",
    "Email communication",
  ],
  STANDARD: [
    "Full community accounting & maintenance",
    "Financial & community reporting",
    "Email communication",
    "Messaging",
  ],
  PREMIUM: [
    "Full community accounting & maintenance",
    "Financial & community reporting",
    "Email communication",
    "Messaging",
    "Task management",
  ],
};

export const PLAN_LABEL = { FREE: "Free", BASIC: "Basic", STANDARD: "Standard", PREMIUM: "Premium" };

export const DEFAULT_PRICES = { BASIC: 100, STANDARD: 120, PREMIUM: 140 }; // cents

export const money = (cents) => `$${(cents / 100).toFixed(2)}`;
