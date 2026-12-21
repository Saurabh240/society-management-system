import NotesPanel from "../components/NotesPanel";
import FilesPanel from "../components/FilesPanel";
import React, { useState, useEffect } from "react";
import { formatPhone } from "@/shared/utils/phone";
import { useParams, useNavigate } from "react-router-dom";
import { MoreVertical, Plus, Pencil, Eye, DollarSign } from "lucide-react";
import { toast } from "react-toastify";
import Card from "@/components/ui/Card";
import Button from "@/components/ui/Button";
import { getUnitById, getUnitsByAssociation } from "../unitApi";
import DetailNav from "@/shared/components/DetailNav";
import useSiblingNav from "@/shared/hooks/useSiblingNav";

export default function UnitView() {
  const { associationId, unitId } = useParams();
  const navigate = useNavigate();

  const pager = useSiblingNav({
    fetchList: () => getUnitsByAssociation(associationId),
    currentId: unitId,
    pathFor: (uid) => `/dashboard/associations/${associationId}/units/view/${uid}`,
  });

  const [unit, setUnit] = useState(null);
  const [loading, setLoading] = useState(true);
  const [activeMenu, setActiveMenu] = useState(null);
  const [menuStyle, setMenuStyle] = useState({});

  useEffect(() => {
    const fetchUnit = async () => {
      try {
        setLoading(true);
        const res = await getUnitById(unitId);
        // Safely handles both wrapped and flat response schemas
        const data = res.data?.data || res.data;
        setUnit(data);
      } catch (error) {
        console.error(error);
        toast.error("Failed to load unit details");
      } finally {
        setLoading(false);
      }
    };
    if (unitId) {
      fetchUnit();
    }
  }, [unitId]);

  // Handle Menu Positioning (Fixed to viewport to prevent clipping)
  const handleToggleMenu = (e, id) => {
    e.stopPropagation();

    if (activeMenu === id) {
      setActiveMenu(null);
      return;
    }

    const rect = e.currentTarget.getBoundingClientRect();
    const spaceBelow = window.innerHeight - rect.bottom;
    const openUpwards = spaceBelow < 120; 

    setMenuStyle({
      position: "fixed",
      top: openUpwards ? rect.top - 10 : rect.bottom + 5,
      left: rect.right - 144,
      zIndex: 9999,
    });

    setActiveMenu(id);
  };

  useEffect(() => {
    const closeMenu = () => setActiveMenu(null);
    window.addEventListener("scroll", closeMenu, true);
    window.addEventListener("click", closeMenu);
    return () => {
      window.removeEventListener("scroll", closeMenu, true);
      window.removeEventListener("click", closeMenu);
    };
  }, []);

  if (loading) return <div className="p-6 text-gray-500 italic">Loading unit details...</div>;
  if (!unit) return <div className="p-6 text-gray-500 text-center">Unit not found</div>;

  const owners = unit?.owners || [];

  return (
    <div className="p-6 max-w-6xl mx-auto text-gray-800">
      <DetailNav
        parentLabel={unit.associationName || "Association"}
        onParent={() => navigate(`/dashboard/associations/${associationId}`)}
        listLabel="Units"
        onList={() => navigate(`/dashboard/associations/${associationId}`, { state: { activeTab: "Units" } })}
        pager={pager}
      />

      <h1 className="text-3xl font-bold mb-8">Unit {unit.unitNumber}</h1>

      {/* --- Unit Information Card --- */}
      <Card className="mb-8 overflow-visible">
        <Card.Content className="p-0">
          <div className="p-6 flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4">
            <h2 className="text-lg font-semibold">Unit Information</h2>
            
            {/* Actions per Figma: View Ledger | Create Invoice | Receive Payment | Edit Unit */}
            <div className="flex flex-wrap gap-2">
              <Button 
                variant="outline"
                onClick={() => navigate(`/dashboard/associations/${associationId}/units/${unitId}/ledger`)}
              >
                View Ledger
              </Button>

              <Button 
                variant="outline"
                onClick={() => navigate(`/dashboard/associations/${associationId}/units/${unitId}/recurring`)}
              >
                Recurring Transactions
              </Button>

              <Button 
                variant="outline"
                onClick={() => navigate(`/dashboard/associations/${associationId}/units/${unitId}/invoice/create`)}
              >
                Create Invoice
              </Button>

              <Button 
                variant="outline"
                onClick={() => navigate(`/dashboard/associations/${associationId}/units/${unitId}/payment/receive`)}
              >
                Receive Payment
              </Button>

              <Button 
                variant="outline"
                onClick={() => navigate(`/dashboard/associations/${associationId}/units/edit/${unitId}`)}
              >
                Edit Unit
              </Button>
            </div>
          </div>

          <div className="px-6 pb-8 grid grid-cols-1 md:grid-cols-2 gap-y-6 gap-x-12">
            <div>
              <label className="text-xs font-semibold text-gray-500 uppercase tracking-wider">Unit Number</label>
              <p className="mt-1 text-gray-900 font-medium">{unit.unitNumber}</p>
            </div>
            <div>
              <label className="text-xs font-semibold text-gray-500 uppercase tracking-wider">Occupancy Status</label>
              <div className="mt-1">
                <span className="px-3 py-1 text-xs font-medium rounded-md bg-blue-50 text-blue-700 border border-blue-100">
                  {unit.occupancyStatus ? unit.occupancyStatus.replace('_', ' ') : '—'}
                </span>
              </div>
            </div>
            <div>
              <label className="text-xs font-semibold text-gray-500 uppercase tracking-wider">Street Address</label>
              <p className="mt-1 text-gray-900">{unit.street || '—'}</p>
            </div>
            <div>
              <label className="text-xs font-semibold text-gray-500 uppercase tracking-wider">City</label>
              <p className="mt-1 text-gray-900">{unit.city || '—'}</p>
            </div>
            <div>
              <label className="text-xs font-semibold text-gray-500 uppercase tracking-wider">State</label>
              <p className="mt-1 text-gray-900">{unit.state || '—'}</p>
            </div>
            <div>
              <label className="text-xs font-semibold text-gray-500 uppercase tracking-wider">ZIP Code</label>
              <p className="mt-1 text-gray-900">{unit.zipCode || '—'}</p>
            </div>
            <div>
              <label className="text-xs font-semibold text-gray-500 uppercase tracking-wider">Balance</label>
              <p className="mt-1 text-blue-600 font-bold">${Number(unit.balance || 0).toFixed(2)}</p>
            </div>
          </div>
        </Card.Content>
      </Card>

      {/* Owners Section */}
      <div className="border border-gray-300 rounded-xl overflow-hidden shadow-sm bg-white">
        <div className="p-6 flex justify-between items-center bg-white border-b border-gray-200">
          <div>
            <h2 className="text-lg font-semibold">Owners</h2>
            <p className="text-sm text-gray-500">
              {owners.length} owner(s) assigned to this unit
            </p>
          </div>

          <Button
            variant="primary"
            leftIcon={<Plus size={16} />}
            onClick={() =>
              navigate(`/dashboard/associations/${associationId}/units/${unitId}/owners/add`)
            }
          >
            Add Owner
          </Button>
        </div>

        <div className="overflow-x-auto overflow-y-visible">
          <table className="w-full table-auto border-collapse">
            <thead style={{ backgroundColor: "#a9c3f7" }}>
              <tr>
                <th className="border-r border-gray-300 p-4 text-xs font-bold uppercase text-gray-800 text-center">Name</th>
                <th className="border-r border-gray-300 p-4 text-xs font-bold uppercase text-gray-800 text-center">Email</th>
                <th className="border-r border-gray-300 p-4 text-xs font-bold uppercase text-gray-800 text-center">Phone</th>
                <th className="border-r border-gray-300 p-4 text-xs font-bold uppercase text-gray-800 text-center">Board Member</th>
                <th className="p-4 text-xs font-bold uppercase text-gray-800 text-center">Actions</th>
              </tr>
            </thead>

            <tbody className="divide-y divide-gray-200">
              {owners.length === 0 ? (
                <tr>
                  <td colSpan="5" className="p-10 text-center text-gray-500 italic">
                    No owners assigned.
                  </td>
                </tr>
              ) : (
                owners.map((owner, index) => (
                  <tr key={owner.id} className="hover:bg-gray-50 transition-colors">
                    <td className={`border-r border-gray-200 p-4 text-sm text-center font-semibold text-blue-900 ${index === owners.length - 1 ? "rounded-bl-xl" : ""}`}>
                      <button
                        type="button"
                        onClick={() => navigate(`/dashboard/associations/${associationId}/units/${unitId}/accounts/${owner.id}`)}
                        className="font-semibold text-blue-800 hover:underline"
                      >
                        {owner.firstName} {owner.lastName}
                      </button>
                    </td>

                    <td className="border-r border-gray-200 p-4 text-sm text-center text-gray-600">
                      {owner.email || "—"}
                    </td>

                    <td className="border-r border-gray-200 p-4 text-sm text-center text-gray-600">
                      {formatPhone(owner.phone) || "—"}
                    </td>

                    <td className="border-r border-gray-200 p-4 text-center">
                      <span className={`px-2.5 py-1 rounded-full text-[10px] font-bold uppercase ${owner.isBoardMember ? "bg-blue-100 text-blue-700" : "bg-gray-100 text-gray-600"}`}>
                        {owner.isBoardMember ? "Yes" : "No"}
                      </span>
                    </td>

                    <td className={`p-4 text-center ${index === owners.length - 1 ? "rounded-br-xl" : ""}`}>
                      <button
                        onClick={(e) => handleToggleMenu(e, owner.id)}
                        className="p-1.5 hover:bg-gray-200 rounded-md transition-colors"
                      >
                        <MoreVertical size={18} className="text-gray-500" />
                      </button>

                      {activeMenu === owner.id && (
                        <div
                          style={menuStyle}
                          className="w-36 bg-white border border-gray-200 rounded-md shadow-2xl py-1 text-left z-9999"
                        >
                          <button
                            onClick={() =>
                              navigate(`/dashboard/associations/${associationId}/units/${unitId}/accounts/${owner.id}`)
                            }
                            className="flex items-center gap-2 w-full px-4 py-2 text-sm hover:bg-blue-50 text-gray-700"
                          >
                            <Eye size={14} className="text-blue-500" /> View
                          </button>

                          <button
                            onClick={() =>
                              navigate(`/dashboard/associations/${associationId}/units/${unitId}/accounts/${owner.id}/edit`)
                            }
                            className="flex items-center gap-2 w-full px-4 py-2 text-sm hover:bg-gray-100 text-gray-700"
                          >
                            <Pencil size={14} className="text-amber-500" /> Edit
                          </button>
                        </div>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
      <div className="mt-6 space-y-6">
        <NotesPanel type="unit" id={unitId} label={`Unit ${unit?.unitNumber || ""}`} />
        <FilesPanel type="unit" id={unitId} label={`Unit ${unit?.unitNumber || ""}`} />
      </div>
    </div>
  );
}

