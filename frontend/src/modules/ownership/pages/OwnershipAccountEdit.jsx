

import { useEffect, useState } from "react";
import { useNavigate, useParams, useLocation } from "react-router-dom";
import { toast } from "react-toastify";
import { getOwnerById, updateOwner } from "../ownershipApi";
import OwnershipAccountForm from "../components/OwnershipAccountForm";

const OwnershipAccountEdit = () => {
  
  const { associationId, unitId, id } = useParams();
  const navigate = useNavigate();
  const { state } = useLocation();

  const [initialData, setInitialData] = useState(null);
  const [fetching, setFetching] = useState(true);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    
    const finalId = id;
    const finalUnitId = unitId || state?.unitId;
    const finalAssocId = associationId || state?.associationId;

    getOwnerById(finalId, finalUnitId, finalAssocId)
      .then((res) => {
        const owner = res.data?.data;
        if (!owner) return;

        setInitialData({
          ...owner,
          associationId:   String(finalAssocId || ""),
          unitId:          String(finalUnitId || ""),
          associationName: owner.associationName || "",
          unitNumber:      owner.unitNumber || "",
          isBoardMember:   Boolean(owner.isBoardMember),
          termStartDate:   owner.termStartDate ? String(owner.termStartDate).slice(0, 10) : "",
          termEndDate:     owner.termEndDate   ? String(owner.termEndDate).slice(0, 10)   : "",
          designation:     owner.designation || "",
          ownershipStartDate: owner.ownershipStartDate ? String(owner.ownershipStartDate).slice(0, 10) : "",
          ownershipEndDate:   owner.ownershipEndDate   ? String(owner.ownershipEndDate).slice(0, 10)   : "",
        });
      })
      .catch(() => toast.error("Failed to load owner details."))
      .finally(() => setFetching(false));
  }, [id, unitId, associationId]); 

  const handleSubmit = async (data) => {
    setLoading(true);
    try {
      await updateOwner(id, data);
      toast.success("Owner updated successfully!");
      
      
      navigate(-1); 
    } catch (err) {
      toast.error(err?.response?.data?.error || "Failed to update owner.");
    } finally {
      setLoading(false);
    }
  };

  if (fetching) return <div className="p-6 text-sm text-blue-400">Loading…</div>;
  if (!initialData) return <div className="p-6 text-sm text-red-500">Owner not found.</div>;

  return (
    <div className="max-w-full w-full">
      <OwnershipAccountForm 
        key={id} 
        initialData={initialData} 
        onSubmit={handleSubmit} 
        loading={loading} 
        mode="edit" 
      />
    </div>
  );
};

export default OwnershipAccountEdit;