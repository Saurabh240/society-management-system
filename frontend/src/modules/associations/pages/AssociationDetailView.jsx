

import { useState, useEffect } from "react";
import { useParams, useNavigate, useLocation } from "react-router-dom";
import { getAssociationById, getAssociations } from "../associationApi";
import DetailNav from "@/shared/components/DetailNav";
import useSiblingNav from "@/shared/hooks/useSiblingNav";

import AssociationOverview from "../components/AssociationOverview";
import AssociationUnits from "../components/AssociationUnits";
import AssociationFinancials from "../components/AssociationFinancials";
import AssociationBoard from "../components/AssociationBoard";
import AssociationFiles from "../components/AssociationFiles";
import NotesPanel from "../components/NotesPanel";

export default function AssociationDetailView() {
  const { id } = useParams();
  const navigate = useNavigate();
  const location = useLocation();

  const pager = useSiblingNav({
    fetchList: getAssociations,
    currentId: id,
    pathFor: (aid) => `/dashboard/associations/${aid}`,
  });

  const [association, setAssociation] = useState(null);
  const [loading, setLoading] = useState(true);

  const tabs = ["Overview", "Units", "Financials", "Board", "Notes", "Files"];

  const [activeTab, setActiveTab] = useState(
    location.state?.activeTab || "Overview"
  );

  useEffect(() => {
    const fetchAssociation = async () => {
      try {
        const res = await getAssociationById(id);
        const data = res?.data?.data;

setAssociation({
  id: data.id,
  name: data.name,
  status: data.status,
  address: data.streetAddress,
  city: data.city,
  state: data.state,
  zip: data.zipCode,
  taxType: data.taxIdentityType,
  taxPayerId: data.taxPayerID,
  totalUnits: data.totalUnits,
});
      } catch (error) {
        console.error("Failed to fetch association", error);
      } finally {
        setLoading(false);
      }
    };

    fetchAssociation();
  }, [id]);

  if (loading) {
    return (
      <div className="p-6 text-gray-600">
        Loading association details...
      </div>
    );
  }

  return (
    <div className="p-6 max-w-6xl mx-auto text-gray-800">

      <DetailNav
        listLabel="Associations"
        onList={() => navigate("/dashboard/associations")}
        pager={pager}
      />

      {/* Title */}
      <h1 className="text-3xl font-bold mb-8">
        {association?.name}
      </h1>

      {/* Tabs */}
      <div className="flex border-b border-gray-200 mb-6">
        {tabs.map((tab) => (
          <button
            key={tab}
            onClick={() => setActiveTab(tab)}
            className={`px-6 py-3 text-sm font-medium relative transition-colors ${
              activeTab === tab
                ? "text-blue-600"
                : "text-gray-500 hover:text-gray-700"
            }`}
          >
            {tab}

            {activeTab === tab && (
              <div className="absolute bottom-0 left-0 right-0 h-0.5 bg-blue-600" />
            )}
          </button>
        ))}
      </div>

      {/* Tab Content */}
      <div className="mt-4">

        {activeTab === "Overview" && (
          <AssociationOverview association={association} />
        )}

        {activeTab === "Units" && (
          <AssociationUnits associationId={id} />
        )}

        {activeTab === "Financials" && (
          <AssociationFinancials associationId={id} />
        )}

        {activeTab === "Board" && (
          <AssociationBoard associationId={id} />
        )}

        {activeTab === "Notes" && (
          <NotesPanel type="association" id={id} label={association?.name || "this association"} />
        )}

        {activeTab === "Files" && (
          <AssociationFiles associationId={id} label={association?.name || "this association"} />
        )}

      </div>

    </div>
  );
}