

import { useState, useEffect } from "react";
import PhoneInput from "@/components/ui/PhoneInput";
import { useNavigate } from "react-router-dom";
import BalanceTypeToggle from "./BalanceTypeToggle";
import Card from '@/components/ui/Card';
import Input from '@/components/ui/Input'; 
import Select from '@/components/ui/Select';
import Button from '@/components/ui/Button';
import { getAssociations } from "../associationApi";

export default function AssociationUnitForm({ onSubmit, initialData = {}, errors = {} }) {
  const navigate = useNavigate();
  const [associations, setAssociations] = useState([]);
  const [loadingAssoc, setLoadingAssoc] = useState(true);

  const [form, setForm] = useState({
    associationId: initialData.associationId || "", 
    unitNumber: initialData.unitNumber || "",
    street: initialData.street || "",
    city: initialData.city || "",
    state: initialData.state || "",
    zipCode: initialData.zipCode || "",
    occupancyStatus: initialData.occupancyStatus || "OWNER_OCCUPIED",
    balance: initialData.balance || 0,
  balanceType: "DEBIT",
    renterFirstName: initialData.renterFirstName || "",
  renterLastName: initialData.renterLastName || "",
  renterEmail: initialData.renterEmail || "",
  renterPhone: initialData.renterPhone || "",

  });

  useEffect(() => {
    async function fetchAssociations() {
      try {
        const res = await getAssociations();
        const data = res.data?.data || res.data || [];
        setAssociations(Array.isArray(data) ? data : []);
      } catch (err) {
        console.error("Failed to fetch associations:", err);
      } finally {
        setLoadingAssoc(false);
      }
    }
    fetchAssociations();
  }, []);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm(prev => ({ ...prev, [name]: value }));
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    onSubmit(form);
  };

 
  const associationOptions = [
    { value: "", label: loadingAssoc ? "Loading..." : "Select Association" },
    ...associations.map(a => ({ label: a.name, value: a.id }))
  ];


  const occupancyOptions = [
    { value: "", label: "Select Occupancy" },
 { label: "Owner Occupied", value: "OWNER_OCCUPIED" },
  { label: "Vacant", value: "VACANT" },
   { label: "Rented", value: "RENTED" },
  ];

  return (
    <div className="p-8 min-h-screen">
      <Card className="max-w-4xl mx-auto shadow-sm border border-gray-200 ">
        <Card.Content className="p-6">
          <form onSubmit={handleSubmit} className="space-y-6">
            
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <Select
                label="Association"
                name="associationId"
                value={form.associationId}
                onChange={handleChange}
                options={associationOptions}
                required
                error={errors.associationId}
              />

              <Input
                label="Unit Number"
                name="unitNumber"
                value={form.unitNumber}
                onChange={handleChange}
                placeholder="Enter unit number"
                required
                error={errors.unitNumber}
              />
            </div>

            <div>
              <h4 className="text-md font-semibold text-gray-700 mb-4 pb-2 ">Unit Address</h4>
              <div className="space-y-4">
                <Input
                  label="Street Address"
                  name="street"
                  value={form.street}
                  onChange={handleChange}
                  placeholder="Enter street address"
                  required
                  error={errors.street}
                />

                <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                  <Input label="City" name="city" value={form.city} onChange={handleChange} placeholder="City" required error={errors.city} />
                  <Input label="State" name="state" value={form.state} onChange={handleChange} placeholder="State" required error={errors.state} />
                  <Input label="ZIP" name="zipCode" value={form.zipCode} onChange={handleChange} placeholder="ZIP" required error={errors.zipCode} />
                </div>
              </div>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <Select
                label="Occupancy Status"
                name="occupancyStatus"
                value={form.occupancyStatus}
                onChange={handleChange}
                options={occupancyOptions}
                required
                error={errors.occupancyStatus}
              />

                 <BalanceTypeToggle value={form.balanceType} onChange={(v) => setForm((p) => ({ ...p, balanceType: v }))} />
                 <Input
                label="Opening Balance Amount"
                name="balance"
                type="number"
                value={form.balance}
                onChange={handleChange}
                placeholder="0.00"
              />
               </div>

            {["OWNER_OCCUPIED", "RENTED"].includes(form.occupancyStatus) && (
                <p className="text-sm text-gray-500">
                  After you click <span className="font-medium text-gray-700">Save Unit</span>, you'll be taken
                  to the Add Owner page for this unit. The owner's name appears in the Units list once the
                  owner is saved.
                </p>
            )}

                       {/* Renter Info */}
                          {form.occupancyStatus === "RENTED" && (
               <section className="space-y-6 pt-6">
              <h4 className="text-gray-900 font-semibold text-lg">
                   Renter Information
                     </h4>

    <div className="grid grid-cols-1 md:grid-cols-2 gap-6">

      <Input
        label="First Name"
        name="renterFirstName"
        value={form.renterFirstName}
        onChange={handleChange}
      />

      <Input
        label="Last Name"
        name="renterLastName"
        value={form.renterLastName}
        onChange={handleChange}
      />

      <Input
        label="Email"
        type="email"
        name="renterEmail"
        value={form.renterEmail}
        onChange={handleChange}
      />

      <PhoneInput
        label="Phone"
        name="renterPhone"
        value={form.renterPhone}
        onChange={handleChange}
      />

    </div>
  </section>
)}
               

            <div className="flex gap-3 pt-4 ">
              <Button type="submit" variant="primary">Save Unit</Button>
              <Button type="button" variant="outline" onClick={() => navigate("/dashboard/associations/units")}>
                Cancel
              </Button>
            </div>
          </form>
        </Card.Content>
      </Card>
    </div>
  );
}