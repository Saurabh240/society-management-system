import Input from "./Input";
import { formatPhoneInput, phoneDigits, PHONE_ERROR } from "@/shared/utils/phone";

// Drop-in replacement for <Input> on phone fields. The form state keeps the
// 10 raw digits; the box shows them as (586) 843-7617.
export default function PhoneInput({ value, onChange, name, error, ...rest }) {
  const digits = phoneDigits(value);
  const partial = digits.length > 0 && digits.length < 10;
  return (
    <Input
      {...rest}
      type="tel"
      inputMode="tel"
      name={name}
      placeholder="(555) 123-4567"
      value={formatPhoneInput(digits)}
      onChange={(e) => onChange({ target: { name, value: phoneDigits(e.target.value) } })}
      error={error || (partial ? PHONE_ERROR : "")}
    />
  );
}
