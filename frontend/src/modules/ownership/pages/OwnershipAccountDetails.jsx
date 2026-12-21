

import { useEffect, useState } from "react";
import { formatPhone } from "@/shared/utils/phone";
import { designationLabel } from "../ownerConstants";
import { fmtDate } from "@/shared/utils/dates";
import { useNavigate, useParams, useLocation } from "react-router-dom";
import { toast } from "react-toastify";
import { Pencil } from "lucide-react";
import { getOwnerById, getAllOwners } from "../ownershipApi";
import DetailNav from "@/shared/components/DetailNav";
import useSiblingNav from "@/shared/hooks/useSiblingNav";
import Card from "@/components/ui/Card";
import Button from "@/components/ui/Button";

const Field = ({ label, value }) => (
  <div>
    <p className="text-sm font-medium text-gray-500 mb-1">{label}</p>
    <p className="text-sm text-gray-800">{value || "—"}</p>
  </div>
);

const OwnershipAccountDetails = () => {
  
  const { associationId, unitId, id } = useParams();
  const navigate  = useNavigate();
  const { state } = useLocation();

  const [owner, setOwner]     = useState(null);
  const [loading, setLoading] = useState(true);

  // Previous / next owner. Opened from a unit -> walk the owners of that association;
  // opened from the Ownership Accounts list -> walk the whole list, in the same order.
  const inUnitContext = !!associationId;
  const currentUnit   = unitId || state?.unitId;
  const pager = useSiblingNav({
    fetchList: getAllOwners,
    currentId: `${id}:${currentUnit}`,
    getId: (r) => `${r.ownerId}:${r.unitId}`,
    filter: inUnitContext ? (r) => String(r.associationId) === String(associationId) : undefined,
    pathFor: (_key, r) => inUnitContext
      ? `/dashboard/associations/${r.associationId}/units/${r.unitId}/accounts/${r.ownerId}`
      : `/dashboard/associations/accounts/${r.ownerId}`,
    stateFor: (_key, r) => ({
      id: r.ownerId,
      associationId: r.associationId,
      associationName: r.associationName,
      unitId: r.unitId,
      unitNumber: r.unitNumber,
    }),
  });

  useEffect(() => {
  
    const finalId = id;
    const finalUnitId = unitId || state?.unitId;
    const finalAssocId = associationId || state?.associationId;

    getOwnerById(finalId, finalUnitId, finalAssocId)
      .then((res) => setOwner(res.data?.data || null))
      .catch(() => toast.error("Failed to load owner details."))
      .finally(() => setLoading(false));
  }, [id, unitId, associationId, state?.unitId, state?.associationId]);
 

  if (loading) return <div className="p-6 text-sm text-blue-900">Loading…</div>;
  if (!owner)  return <div className="p-6 text-sm text-red-500">Owner not found.</div>;

  const unitNumber      = owner.unitNumber      || state?.unitNumber      || "—";
  const associationName = owner.associationName || state?.associationName || "—";
  const fullName        = `${owner.firstName} ${owner.lastName}`;
  const hasAltAddress   = [owner.altStreet, owner.altCity, owner.altState, owner.altZip].some(Boolean);

  return (
    <div className="p-6 max-w-6xl mx-auto text-gray-800">

      <DetailNav
        parentLabel={inUnitContext ? `Unit ${unitNumber}` : "Ownership Accounts"}
        onParent={() => navigate(inUnitContext
          ? `/dashboard/associations/${associationId}/units/view/${unitId}`
          : "/dashboard/associations/accounts")}
        listLabel="Ownership Accounts"
        onList={inUnitContext ? () => navigate("/dashboard/associations/accounts") : undefined}
        pager={pager}
      />

      {/* Page title + Edit button */}
      <div className="flex items-center justify-between mb-8">
        <h1 className="text-3xl font-bold">{fullName}</h1>
        <Button
          variant="primary"
          onClick={() => {
           
            const editPath = associationId 
              ? `/dashboard/associations/${associationId}/units/${unitId}/accounts/${id}/edit`
              : `/dashboard/associations/accounts/${id}/edit`;
            navigate(editPath, { state });
          }}
        >
          <Pencil size={14} className="mr-2" /> Edit Owner
        </Button>
      </div>

      <Card className="shadow-sm">
        <Card.Content className="p-8 space-y-10">

          {/* Association + Unit */}
          <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
            <Field label="Association" value={associationName} />
            <Field label="Unit"        value={unitNumber} />
          </div>

          {/* Owner Information */}
          <section className="space-y-6">
            <h4 className="text-lg font-semibold">Owner Information</h4>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              <Field label="First Name" value={owner.firstName} />
              <Field label="Last Name"  value={owner.lastName} />
            </div>
          </section>

          {/* Ownership Period */}
          <section className="space-y-6">
            <h4 className="text-lg font-semibold">Ownership Period</h4>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              <Field label="Start Date" value={fmtDate(owner.ownershipStartDate)} />
              <Field label="End Date"   value={owner.ownershipEndDate ? fmtDate(owner.ownershipEndDate) : "Current owner"} />
            </div>
          </section>

          {/* Primary Address */}
          <section className="space-y-6">
            <h4 className="text-lg font-semibold">Primary Address</h4>
            <div className="grid grid-cols-1 gap-4">
              <Field label="Street Address" value={owner.primaryStreet} />
              <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
                <Field label="City"     value={owner.primaryCity} />
                <Field label="State"    value={owner.primaryState} />
                <Field label="ZIP Code" value={owner.primaryZip} />
              </div>
            </div>
          </section>

          {/* Alternative Address */}
          {hasAltAddress && (
            <section className="space-y-6">
              <h4 className="text-lg font-semibold">Alternative Address</h4>
              <div className="grid grid-cols-1 gap-4">
                <Field label="Street Address" value={owner.altStreet} />
                <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
                  <Field label="City"     value={owner.altCity} />
                  <Field label="State"    value={owner.altState} />
                  <Field label="ZIP Code" value={owner.altZip} />
                </div>
              </div>
            </section>
          )}

          {/* Contact Information */}
          <section className="space-y-6">
            <h4 className="text-lg font-semibold">Contact Information</h4>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              <Field label="Email Address"     value={owner.email} />
              <Field label="Alternative Email" value={owner.altEmail} />
              <Field label="Phone Number"      value={formatPhone(owner.phone)} />
              <Field label="Alternative Phone" value={formatPhone(owner.altPhone)} />
            </div>
          </section>

          {/* Board Member Status */}
          <section className="space-y-6 pt-4">
            <h4 className="text-lg font-semibold border-b border-gray-100 pb-2 text-gray-900">Board Member Status</h4>
            <div className="flex items-center">
              <span
                className="inline-block px-3 py-1 text-xs font-semibold rounded-full"
                style={
                  owner.isBoardMember
                    ? { backgroundColor: "#EEF1F9", color: "#1A2B6B", border: "1px solid #1A2B6B" }
                    : { backgroundColor: "#f3f4f6", color: "#6b7280", border: "1px solid #e5e7eb" }
                }
              >
                {owner.isBoardMember ? "Yes — Board Member" : "No"}
              </span>
            </div>

            {owner.isBoardMember && (
              <div className="grid grid-cols-1 md:grid-cols-3 gap-6 p-6 bg-gray-50/50 rounded-xl border border-gray-200">
                <Field label="Designation"   value={designationLabel(owner.designation)} />
                <Field label="Term Start Date" value={fmtDate(owner.termStartDate)} />
                <Field label="Term End Date"   value={fmtDate(owner.termEndDate)} />
              </div>
            )}
          </section>

        </Card.Content>
      </Card>
    </div>
  );
};

export default OwnershipAccountDetails;