

import { useState, useEffect } from "react";
import { useNavigate, useParams, useLocation } from "react-router-dom";
import { ChevronLeft, Info } from "lucide-react";
import { toast } from "react-toastify";
import Card from "@/components/ui/Card";
import Button from "@/components/ui/Button";
import Input from "@/components/ui/Input";
import PhoneInput from "@/components/ui/PhoneInput";
import Select from "@/components/ui/Select";
import StateSelect, { isValidZipCode } from "@/shared/components/StateSelect";

import { createOwner, replaceOwner, getOwnersByUnit } from "../../ownership/ownershipApi";
import { BOARD_DESIGNATIONS, todayISO } from "../../ownership/ownerConstants";
import { isValidPhone, PHONE_ERROR } from "@/shared/utils/phone";
import { getAssociations } from "../associationApi"; 
import { getUnitsByAssociation } from "../unitApi";

export default function OwnerAdd() {
  const navigate = useNavigate();
  const { associationId: routeAssociationId, unitId: routeUnitId, id: replaceId } = useParams();
  const { state: navState } = useLocation();
  const isReplace = !!replaceId;
  const urlAssociationId = isReplace ? String(navState?.associationId || "") : routeAssociationId;
  const urlUnitId = isReplace ? String(navState?.unitId || "") : routeUnitId;

  const [associations, setAssociations] = useState([]);
  const [units, setUnits] = useState([]);
  const [unitRecords, setUnitRecords] = useState([]);
  const [existingOwners, setExistingOwners] = useState([]);
  const [loading, setLoading] = useState(false);
  const [errors, setErrors] = useState({});

  const [formData, setFormData] = useState({
    association: urlAssociationId || "",
    unit: urlUnitId || "",
    firstName: "",
    lastName: "",
    streetAddress: "",
    city: "",
    state: "",
    zipCode: "",
    altStreetAddress: "",
    altCity: "",
    altState: "",
    altZipCode: "",
    email: "",
    altEmail: "",
    phone: "",
    altPhone: "",
    sameAsUnit: false,
    ownershipStartDate: todayISO(),
    ownershipEndDate: "",
    isBoardMember: false,
    termStartDate: "",
    termEndDate: "",
    designation: "",
  });

  useEffect(() => {
    const fetchAssociations = async () => {
      try {
        const res = await getAssociations(); 
        const list = res?.data?.data || res?.data || [];
        const formattedList = list.map(a => ({ 
          label: a.name, 
          value: String(a.id) 
        }));
        setAssociations(formattedList);
      } catch (err) {
        console.error("Failed to fetch associations", err);
      }
    };
    fetchAssociations();
  }, []);

  useEffect(() => {
    if (formData.association) {
      const fetchUnits = async () => {
        try {
          const res = await getUnitsByAssociation(formData.association);
          const list = res?.data?.data || [];
          setUnitRecords(list);
          setUnits(list.map(u => ({ 
            label: String(u.unitNumber),   
            value: String(u.id) 
          })));
        } catch (err) {
          console.error("Failed to fetch units", err);
          setUnits([]);
        }
      };
      fetchUnits();
    } else {
      setUnits([]);
      setUnitRecords([]);
    }
  }, [formData.association]);

  // Issue 5: tell the user when the unit already has an owner (co-owner).
  useEffect(() => {
    if (!formData.unit) return;
    let cancelled = false;
    getOwnersByUnit(formData.unit)
      .then((res) => { if (!cancelled) setExistingOwners(res?.data?.data || []); })
      .catch(() => { if (!cancelled) setExistingOwners([]); });
    return () => { cancelled = true; };
  }, [formData.unit]);

  const selectedUnit = unitRecords.find((u) => String(u.id) === String(formData.unit));
  const unitAddress = selectedUnit
    ? { streetAddress: selectedUnit.street || "", city: selectedUnit.city || "", state: selectedUnit.state || "", zipCode: selectedUnit.zipCode || "" }
    : null;

  // Issue 4: "primary address is the same as the unit address"
  useEffect(() => {
    if (formData.sameAsUnit && unitAddress) {
      setFormData((p) => ({ ...p, ...unitAddress }));
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [formData.sameAsUnit, selectedUnit]);

  const handleChange = (e) => {
    const { name, value, type, checked } = e.target;
    
    if (name === "association") {
      setExistingOwners([]);
      setFormData(prev => ({ ...prev, association: value, unit: "", sameAsUnit: false }));
    } else if (name === "unit") {
      setExistingOwners([]);
      setFormData(prev => ({ ...prev, unit: value }));
    } else {
      setFormData((prev) => ({
        ...prev,
        [name]: type === "checkbox" ? checked : value,
      }));
    }

    if (errors[name]) {
      setErrors((prev) => ({ ...prev, [name]: "" }));
    }
  };

  const handleGoBack = () => {
    navigate(-1);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    const newErrors = {};
    if (formData.zipCode && !isValidZipCode(formData.zipCode)) {
      newErrors.zipCode = "Invalid ZIP code format (e.g. 12345 or 12345-6789)";
    }
    if (formData.altZipCode && !isValidZipCode(formData.altZipCode)) {
      newErrors.altZipCode = "Invalid ZIP code format (e.g. 12345 or 12345-6789)";
    }
    if (!isValidPhone(formData.phone) || formData.phone.length !== 10) newErrors.phone = PHONE_ERROR;
    if (formData.altPhone && !isValidPhone(formData.altPhone)) newErrors.altPhone = PHONE_ERROR;
    if (!formData.ownershipStartDate) newErrors.ownershipStartDate = "Ownership start date is required";
    if (formData.ownershipEndDate && formData.ownershipStartDate && formData.ownershipEndDate < formData.ownershipStartDate) {
      newErrors.ownershipEndDate = "End date cannot be before the start date";
    }
    if (formData.isBoardMember && !formData.designation) newErrors.designation = "Select a designation";
    if (formData.isBoardMember && formData.termStartDate && formData.termEndDate && formData.termEndDate < formData.termStartDate) {
      newErrors.termEndDate = "Term end date cannot be before the start date";
    }
    if (Object.keys(newErrors).length > 0) {
      setErrors(newErrors);
      toast.error(Object.values(newErrors)[0] + (Object.keys(newErrors).length > 1 ? ` (and ${Object.keys(newErrors).length - 1} more)` : ""));
      return;
    }

    setLoading(true);

    const payload = {
      unitId: Number(formData.unit),
      associationId: Number(formData.association),
      firstName: formData.firstName,
      lastName: formData.lastName,
      primaryStreet: formData.streetAddress,
      primaryCity: formData.city,
      primaryState: formData.state,
      primaryZip: formData.zipCode,
      altStreet: formData.altStreetAddress || null,
      altCity: formData.altCity || null,
      altState: formData.altState || null,
      altZip: formData.altZipCode || null,
      email: formData.email,
      altEmail: formData.altEmail || null,
      phone: formData.phone,
      altPhone: formData.altPhone || null,
      ownershipStartDate: formData.ownershipStartDate,
      ownershipEndDate: formData.ownershipEndDate || null,
      isBoardMember: formData.isBoardMember,
      ...(formData.isBoardMember && {
        designation: formData.designation,
        termStartDate: formData.termStartDate || null,
        termEndDate: formData.termEndDate || null,
      }),
    };

    try {
      const res = isReplace ? await replaceOwner(replaceId, payload) : await createOwner(payload);
      if (res.data?.success) {
        toast.success(isReplace ? "Owner replaced. The previous owner is now a former owner." : "Owner added successfully");
        navigate("/dashboard/associations/accounts");
      }
    } catch (error) {
      // the global interceptor already shows the server message as a toast
      console.error("Error creating owner:", error);
      if (!error.response) toast.error("Could not reach the server. Please try again.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="p-6 max-w-6xl mx-auto text-gray-800">
      <button
        onClick={handleGoBack}
        className="flex items-center text-blue-900 hover:text-blue-800 mb-4 transition-colors font-medium text-sm group"
      >
        <ChevronLeft size={18} className="mr-1 group-hover:-translate-x-1 transition-transform" />
        <span>Back to Ownership Accounts</span>
      </button>

      <h1 className="text-3xl font-bold mb-6">{isReplace ? "Replace Owner" : "Add Owner"}</h1>

      {isReplace && (
        <div className="mb-6 flex items-center gap-3 rounded-lg border border-amber-300 bg-amber-50 px-5 py-4 text-amber-900">
          <Info size={20} className="shrink-0" />
          <span>
            You are replacing {navState?.ownerName || "the current owner"}. They will be kept on record as a former owner
            with their ledger and communication history, and the new owner takes over this unit.
          </span>
        </div>
      )}

      {!isReplace && existingOwners.length > 0 && (
        <div className="mb-6 flex items-center gap-3 rounded-lg border border-gray-300 bg-gray-50 px-5 py-4 text-gray-800">
          <Info size={20} className="shrink-0" />
          <span>
            This unit already has {existingOwners.length} owner{existingOwners.length > 1 ? "s" : ""}:{" "}
            {existingOwners.map((o) => `${o.firstName} ${o.lastName}`).join(", ")}. You are adding a co-owner.
          </span>
        </div>
      )}

      <form onSubmit={handleSubmit}>
        <Card className="shadow-sm">
          <Card.Content className="p-8 space-y-10">
            {/* Association + Unit Dropdowns */}
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              <Select
                label="Association"
                name="association"
                value={formData.association}
                onChange={handleChange}
                required
                disabled={isReplace}
                options={[
                  { label: "Select Association", value: "", disabled: true },
                  ...associations
                ]}
              />

              <Select
                label="Unit"
                name="unit"
                value={formData.unit}
                onChange={handleChange}
                required
                disabled={!formData.association || isReplace}
                options={[
                  { label: "Select Unit", value: "", disabled: true },
                  ...units
                ]}
              />
            
            </div>

            {/* Owner Info */}
            <section className="space-y-6">
              <h4 className="text-lg font-semibold">Owner Information</h4>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                <Input label="First Name" name="firstName" value={formData.firstName} onChange={handleChange} required />
                <Input label="Last Name" name="lastName" value={formData.lastName} onChange={handleChange} required />
              </div>
            </section>

            {/* Ownership Period (Issue 3) */}
            <section className="space-y-6">
              <h4 className="text-lg font-semibold">Ownership Period</h4>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                <Input label="Start Date" type="date" name="ownershipStartDate" value={formData.ownershipStartDate} onChange={handleChange} required error={errors.ownershipStartDate} />
                <Input label="End Date" type="date" name="ownershipEndDate" value={formData.ownershipEndDate} onChange={handleChange} error={errors.ownershipEndDate} helperText="Leave blank while this owner remains associated with the unit." />
              </div>
            </section>

            {/* Primary Address */}
            <section className="space-y-6">
              <h4 className="text-lg font-semibold">Primary Address</h4>
              <label className={`inline-flex items-center gap-3 ${formData.unit ? "cursor-pointer" : "opacity-50 cursor-not-allowed"}`}>
                <input
                  type="checkbox"
                  name="sameAsUnit"
                  checked={formData.sameAsUnit}
                  disabled={!formData.unit}
                  onChange={handleChange}
                  className="h-5 w-5 rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                />
                <span className="text-gray-800 font-medium">Primary address is the same as the unit address</span>
              </label>
              <Input label="Street Address" name="streetAddress" value={formData.streetAddress} onChange={handleChange} required />
              <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
                <Input label="City" name="city" value={formData.city} onChange={handleChange} required />
                <StateSelect label="State" name="state" value={formData.state} onChange={handleChange} required error={errors.state} />
                <Input label="ZIP Code" name="zipCode" value={formData.zipCode} onChange={handleChange} required error={errors.zipCode} placeholder="e.g. 12345 or 12345-6789" />
              </div>
            </section>

            {/* Alternative Address */}
            <section className="space-y-6">
              <h4 className="text-lg font-semibold">Alternative Address (Optional)</h4>
              <Input label="Street Address" name="altStreetAddress" value={formData.altStreetAddress} onChange={handleChange} />
              <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
                <Input label="City" name="altCity" value={formData.altCity} onChange={handleChange} />
                <StateSelect label="State" name="altState" value={formData.altState} onChange={handleChange} error={errors.altState} />
                <Input label="ZIP Code" name="altZipCode" value={formData.altZipCode} onChange={handleChange} error={errors.altZipCode} placeholder="e.g. 12345 or 12345-6789" />
              </div>
            </section>

            {/* Contact Information */}
            <section className="space-y-6">
              <h4 className="text-lg font-semibold">Contact Information</h4>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                <Input label="Email Address" type="email" name="email" value={formData.email} onChange={handleChange} required />
                <Input label="Alternative Email" type="email" name="altEmail" value={formData.altEmail} onChange={handleChange} />
                <PhoneInput label="Phone Number" name="phone" value={formData.phone} onChange={handleChange} required error={errors.phone} />
                <PhoneInput label="Alternative Phone" name="altPhone" value={formData.altPhone} onChange={handleChange} error={errors.altPhone} />
              </div>
            </section>

            {/* Board Member Status */}
            <section className="space-y-6 pt-4">
              <h4 className="text-lg font-semibold border-b border-gray-100 pb-2 text-gray-900">Board Member Status</h4>
              <div className="flex items-center">
                <label className="inline-flex items-center cursor-pointer group">
                  <input
                    type="checkbox"
                    name="isBoardMember"
                    checked={formData.isBoardMember}
                    onChange={handleChange}
                    className="h-5 w-5 rounded border-gray-300 text-blue-600 focus:ring-blue-500 cursor-pointer"
                  />
                  <span className="ml-3 text-gray-700 font-medium">Owner is a Board Member</span>
                </label>
              </div>

              {formData.isBoardMember && (
                <div className="grid grid-cols-1 md:grid-cols-3 gap-6 p-6 bg-gray-50/50 rounded-xl border border-gray-200">
                  <Input label="Term Start Date (optional)" type="date" name="termStartDate" value={formData.termStartDate} onChange={handleChange} />
                  <Input label="Term End Date (optional)" type="date" name="termEndDate" value={formData.termEndDate} onChange={handleChange} error={errors.termEndDate} />
                  <Select
                    label="Designation"
                    name="designation"
                    value={formData.designation}
                    onChange={handleChange}
                    required
                    error={errors.designation}
                    options={[
                      { label: "Select Designation", value: "", disabled: true },
                      ...BOARD_DESIGNATIONS,
                    ]}
                  />
                </div>
              )}
            </section>
          </Card.Content>

          <Card.Footer className="px-8 py-6 flex gap-4 border-none">
            <Button variant="primary" type="submit" disabled={loading}>
              {loading ? "Saving..." : isReplace ? "Replace Owner" : "Add Owner"}
            </Button>
            <Button variant="outline" type="button" onClick={handleGoBack}>
              Cancel
            </Button>
          </Card.Footer>
        </Card>
      </form>
    </div>
  );
}

