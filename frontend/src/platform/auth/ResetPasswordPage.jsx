import { useState, useEffect } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { Eye, EyeOff } from "lucide-react";

import Button from "../../components/ui/Button";
import Card from "../../components/ui/Card";
import Input from "../../components/ui/Input";
import httpClient from "../../api/httpClient";

export default function ResetPasswordPage() {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const token = params.get("token");

  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [show, setShow] = useState(false);
  const [errors, setErrors] = useState({});
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    document.title = "Set Password | GSTechSystem";
  }, []);

  const validate = () => {
    const e = {};
    if (!password) e.password = "Password is required";
    else if (password.length < 8) e.password = "Password must be at least 8 characters";
    else if (!/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).+$/.test(password))
      e.password = "Include uppercase, lowercase & number";
    if (confirm !== password) e.confirm = "Passwords do not match";
    return e;
  };

  const handleSubmit = async (ev) => {
    ev.preventDefault();
    const v = validate();
    setErrors(v);
    if (Object.keys(v).length > 0) return;

    try {
      setLoading(true);
      await httpClient.post("/users/reset-password", { token, newPassword: password });
      navigate("/login", {
        replace: true,
        state: { message: "Password set successfully. Please log in." },
      });
    } catch (err) {
      const data = err.response?.data;
      setErrors({
        general:
          data?.message ||
          "This link is invalid or has expired. Ask your administrator to invite you again.",
      });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-gray-100 px-4">
      <Card className="w-full max-w-md">
        <Card.Header className="text-center">
          <Card.Title>Set your password</Card.Title>
        </Card.Header>

        <Card.Content>
          {!token ? (
            <p className="text-red-500 text-sm text-center">
              This link is missing its token. Please use the link from your invitation email.
            </p>
          ) : (
            <form onSubmit={handleSubmit} className="space-y-5">
              {errors.general && (
                <p className="text-red-500 text-sm text-center">{errors.general}</p>
              )}

              <div className="relative">
                <Input
                  label="New password"
                  type={show ? "text" : "password"}
                  placeholder="Enter a new password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  error={errors.password}
                  required
                />
                <div
                  className="absolute right-3 top-10 cursor-pointer text-gray-500"
                  onClick={() => setShow(!show)}
                >
                  {show ? <EyeOff size={18} /> : <Eye size={18} />}
                </div>
              </div>

              <Input
                label="Confirm password"
                type={show ? "text" : "password"}
                placeholder="Re-enter the password"
                value={confirm}
                onChange={(e) => setConfirm(e.target.value)}
                error={errors.confirm}
                required
              />

              <Button type="submit" fullWidth loading={loading} disabled={loading}>
                Set Password
              </Button>
            </form>
          )}
        </Card.Content>

        <Card.Footer className="text-center">
          <p className="text-sm text-gray-600">
            <span className="text-blue-600 cursor-pointer" onClick={() => navigate("/login")}>
              Back to login
            </span>
          </p>
        </Card.Footer>
      </Card>
    </div>
  );
}
