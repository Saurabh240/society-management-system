import React, { useEffect, useState } from "react";
import Card from "@/components/ui/Card";
import Button from "@/components/ui/Button";
import Input from "@/components/ui/Input";
import Select from "@/components/ui/Select";

import { inviteUser, listTenantRoles } from "@/modules/settings/api/settingsApi";
import { toast } from "react-toastify";


const InviteUserModal = ({ isOpen, onClose, onSuccess }) => {
  const [form, setForm] = useState({
    firstName: "",
    lastName: "",
    email: "",
    role: "",
  });

  const [roleOptions, setRoleOptions] = useState([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!isOpen) return;
    listTenantRoles()
      .then((rows) => setRoleOptions(rows.map((r) => ({ label: r.name, value: String(r.id) }))))
      .catch(() => setRoleOptions([]));
  }, [isOpen]);
  const [errors, setErrors] = useState({});

  if (!isOpen) return null;

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
  };

  const validate = () => {
    const newErrors = {};

    if (!form.firstName.trim()) newErrors.firstName = "First name is required";
    if (!form.lastName.trim()) newErrors.lastName = "Last name is required";
    if (!form.email.trim()) {
      newErrors.email = "Email is required";
    } else if (!/^\S+@\S+\.\S+$/.test(form.email)) {
      newErrors.email = "Invalid email format";
    }

    if (!form.role) newErrors.role = "Role is required";

    setErrors(newErrors);
    return Object.keys(newErrors).length === 0;
  };

  const handleSubmit = async () => {
    if (!validate()) return;

    try {
      setLoading(true);

      await inviteUser({
        firstName: form.firstName.trim(),
        lastName: form.lastName.trim(),
        email: form.email.trim(),
        roleId: Number(form.role),
      });

      toast.success("User invited successfully");

      onSuccess?.(); // refresh list
      onClose();

      setForm({ firstName: "", lastName: "", email: "", role: "" });
    } catch (err) {
      console.error(err);
      const data = err.response?.data;
      toast.error(data?.message || data?.error || (typeof data === "string" ? data : "") || "Failed to invite user");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
      <Card className="w-full max-w-md p-6">
        <h2 className="text-lg font-semibold mb-6">Invite User</h2>

        {/* Name */}
        <div className="grid grid-cols-2 gap-3 mb-4">
          <div>
            <p className="text-sm font-medium mb-1">First name</p>
            <Input
              value={form.firstName}
              onChange={(e) => handleChange("firstName", e.target.value)}
            />
            {errors.firstName && (
              <p className="text-xs text-red-500 mt-1">{errors.firstName}</p>
            )}
          </div>
          <div>
            <p className="text-sm font-medium mb-1">Last name</p>
            <Input
              value={form.lastName}
              onChange={(e) => handleChange("lastName", e.target.value)}
            />
            {errors.lastName && (
              <p className="text-xs text-red-500 mt-1">{errors.lastName}</p>
            )}
          </div>
        </div>

        {/* Email */}
        <div className="mb-4">
          <p className="text-sm font-medium mb-1">Email</p>
          <Input
            value={form.email}
            onChange={(e) => handleChange("email", e.target.value)}
          />
          {errors.email && (
            <p className="text-xs text-red-500 mt-1">{errors.email}</p>
          )}
        </div>

        {/* Role */}
        <div className="mb-6">
          <p className="text-sm font-medium mb-1">Role</p>
          <Select
            options={roleOptions}
            value={form.role}
            onChange={(e) => handleChange("role", e.target.value)}
          />
          {errors.role && (
            <p className="text-xs text-red-500 mt-1">{errors.role}</p>
          )}
        </div>

        {/* Actions */}
        <div className="flex justify-end gap-3">
          <Button variant="outline" onClick={onClose}>
            Cancel
          </Button>
          <Button onClick={handleSubmit} disabled={loading}>
            {loading ? "Inviting..." : "Invite"}
          </Button>
        </div>
      </Card>
    </div>
  );
};

export default InviteUserModal;