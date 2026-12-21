

import React, { useState, useEffect } from "react";
import { useNavigate } from "react-router-dom";
import { toast } from "react-toastify";
import { MoreVertical, Eye, Edit, Trash2, Loader2, Plus } from "lucide-react";
import Button from "@/components/ui/Button";

import { getUnitsByAssociation, deleteUnit } from "../unitApi";

export default function AssociationUnits({ associationId }) {
  const navigate = useNavigate();

  const [units, setUnits] = useState([]);
  const [loading, setLoading] = useState(true);

  // Menu & Modal States
  const [activeMenu, setActiveMenu] = useState(null);
  const [menuStyle, setMenuStyle] = useState({});
  const [confirmDeleteId, setConfirmDeleteId] = useState(null);
  const [, setDeletingId] = useState(null);

  useEffect(() => {
    fetchUnits();
  }, [associationId]);

  // Handle Menu Positioning
  const handleToggleMenu = (e, id) => {
    if (activeMenu === id) {
      setActiveMenu(null);
    } else {
      const rect = e.currentTarget.getBoundingClientRect();
      setMenuStyle({
        position: "fixed",
        top: rect.bottom + 5,
        left: rect.right - 144,
        zIndex: 9999,
      });
      setActiveMenu(id);
    }
  };

  // Close menu on scroll
  useEffect(() => {
    const handleScroll = () => setActiveMenu(null);
    window.addEventListener("scroll", handleScroll, true);
    return () => window.removeEventListener("scroll", handleScroll, true);
  }, []);

  const fetchUnits = async () => {
    try {
      setLoading(true);
      const res = await getUnitsByAssociation(associationId);
      setUnits(res.data.data || []);
    } catch {
      toast.error("Failed to load units");
    } finally {
      setLoading(false);
    }
  };

  const handleDeleteExecute = async () => {
    try {
      setDeletingId(confirmDeleteId);
      await deleteUnit(confirmDeleteId);
      toast.success("Unit deleted successfully");
      setUnits((prev) => prev.filter((u) => u.id !== confirmDeleteId));
    } catch (err) {
      if (!err.response) toast.error("Failed to delete unit");
    } finally {
      setDeletingId(null);
      setConfirmDeleteId(null);
    }
  };

  return (
    <div className="p-2 sm:p-0">
      {/* DELETE MODAL */}
     
       {confirmDeleteId && (
        <div className="fixed inset-0 z-10000 flex items-center justify-center bg-black/40 px-4">
          <div className="bg-white rounded-xl shadow-xl p-6 w-full max-w-sm text-center">
            <h3 className="font-bold mb-2">Delete Association</h3>
            <p className="text-sm text-gray-500 mb-6">Are you sure?</p>
            <div className="flex justify-center gap-3">
              <button onClick={() => setConfirmDeleteId(null)} className="px-4 py-2 border rounded-lg">Cancel</button>
              <button onClick={handleDeleteExecute} className="px-4 py-2 bg-red-600 text-white rounded-lg">Delete</button>
            </div>
          </div>
        </div>
      )}

      {/* ADD UNIT BUTTON */}
      <div className="flex justify-end mb-4">
        <Button
          variant="primary"
          size="sm"
          onClick={() => navigate(`/dashboard/associations/${associationId}/units/add`)}
          leftIcon={<Plus size={16} strokeWidth={2.5} />}
        >
          Add Unit
        </Button>
      </div>

      {/* NEW TABLE UI */}
      <div className="w-full border border-gray-300 rounded-xl bg-white shadow-sm overflow-x-auto">
        <table className="w-full table-auto border-collapse min-w-700px">
          <thead style={{ backgroundColor: "#a9c3f7" }}>
            <tr>
              <th className="border-r border-gray-300 p-4 text-xs font-bold uppercase text-gray-800 text-center rounded-tl-xl">Unit Number</th>
              <th className="border-r border-gray-300 p-4 text-xs font-bold uppercase text-gray-800 text-center">Address</th>
              <th className="border-r border-gray-300 p-4 text-xs font-bold uppercase text-gray-800 text-center">Status</th>
              <th className="border-r border-gray-300 p-4 text-xs font-bold uppercase text-gray-800 text-center">Occupancy</th>
              <th className="border-r border-gray-300 p-4 text-xs font-bold uppercase text-gray-800 text-center">Owner</th>
              <th className="border-r border-gray-300 p-4 text-xs font-bold uppercase text-gray-800 text-center">Balance</th>
              <th className="p-4 text-xs font-bold uppercase text-gray-800 text-center rounded-tr-xl">Actions</th>
            </tr>
          </thead>

          <tbody className="divide-y divide-gray-200">
            {loading ? (
              <tr>
                <td colSpan="7" className="p-10 text-center text-gray-500">
                  <div className="flex items-center justify-center gap-2">
                    <Loader2 size={20} className="animate-spin text-blue-900" />
                    <span>Loading units...</span>
                  </div>
                </td>
              </tr>
            ) : units.length === 0 ? (
              <tr>
                <td colSpan="7" className="p-10 text-center text-gray-500 italic">No units found.</td>
              </tr>
            ) : (
              units.map((unit, index) => (
                <tr key={unit.id} className="hover:bg-gray-50 transition-colors">
                  {/* Unit Number with Hyperlink */}
                  <td className={`border-r border-gray-200 p-4 text-sm text-center font-semibold ${index === units.length - 1 ? "rounded-bl-xl" : ""}`}>
                    <button 
                      onClick={() => navigate(`/dashboard/associations/${associationId}/units/view/${unit.id}`)} 
                      className="text-blue-900 hover:underline hover:text-blue-700 transition-colors"
                    >
                      {unit.unitNumber}
                    </button>
                  </td>

                  <td className="border-r border-gray-200 p-4 text-center text-xs text-gray-600">
                    {unit.street}, {unit.city}, {unit.state}
                  </td>

                  <td className="border-r border-gray-200 p-4 text-center">
                    <span className={`px-2.5 py-1 rounded border text-xs font-medium ${unit.status === "INACTIVE" ? "bg-gray-100 text-gray-500 border-gray-300" : "bg-green-50 text-green-700 border-green-300"}`}>
                      {unit.status === "INACTIVE" ? "Inactive" : "Active"}
                    </span>
                  </td>
                  <td className="border-r border-gray-200 p-4 text-center">
                    <span className={`px-2.5 py-1 rounded-full text-[10px] font-bold uppercase ${unit.occupancyStatus === "VACANT" ? "bg-red-100 text-red-700" : "bg-blue-100 text-blue-700"}`}>
                      {unit.occupancyStatus}
                    </span>
                  </td>

                  <td className="border-r border-gray-200 p-4 text-gray-900 text-center text-sm">
                    {Array.isArray(unit.ownerNames) && unit.ownerNames.length > 0 ? (
                        unit.ownerNames.map((owner, i) => unit.ownerIds?.[i] ? (
                          <div key={i}>
                            <button type="button" className="text-blue-800 hover:underline"
                              onClick={() => navigate(`/dashboard/associations/${unit.associationId ?? associationId}/units/${unit.id}/accounts/${unit.ownerIds[i]}`)}>
                              {owner}
                            </button>
                          </div>
                        ) : <div key={i}>{owner}</div>)
                    ) : unit.occupancyStatus && unit.occupancyStatus !== "VACANT" ? (
                        <button
                            onClick={() => navigate(`/dashboard/associations/${unit.associationId ?? associationId}/units/${unit.id}/owners/add`)}
                            className="text-blue-700 hover:underline text-xs font-semibold"
                        >
                          + Add owner
                        </button>
                    ) : "—"}
                  </td>

                  <td className="border-r border-gray-200 p-4 text-center font-mono text-sm">
                    <span className={(unit.balance || 0) < 0 ? "text-red-600 font-bold" : "text-gray-900"}>
                      ${Number(unit.balance || 0).toFixed(2)}
                    </span>
                  </td>

                  <td className={`p-4 text-center ${index === units.length - 1 ? "rounded-br-xl" : ""}`}>
                    <button 
                      onClick={(e) => handleToggleMenu(e, unit.id)} 
                      className="p-1.5 hover:bg-gray-200 rounded-md transition-colors"
                    >
                      <MoreVertical size={18} className="text-gray-500" />
                    </button>

                    {activeMenu === unit.id && (
                      <>
                        <div className="fixed inset-0 z-9998" onClick={() => setActiveMenu(null)} />
                        <div 
                          style={menuStyle} 
                          className="w-36 bg-white border border-gray-200 rounded-md shadow-2xl py-1 text-left animate-in fade-in zoom-in duration-75"
                        >
                          <button 
                            onClick={() => navigate(`/dashboard/associations/${associationId}/units/view/${unit.id}`)} 
                            className="flex items-center w-full px-4 py-2 text-sm hover:bg-blue-50 gap-2 text-gray-700"
                          >
                            <Eye size={14} className="text-blue-500" /> View
                          </button>
                          <button 
                            onClick={() => navigate(`/dashboard/associations/${associationId}/units/edit/${unit.id}`)} 
                            className="flex items-center w-full px-4 py-2 text-sm hover:bg-gray-100 gap-2 text-gray-700"
                          >
                            <Edit size={14} className="text-amber-500" /> Edit
                          </button>
                          <div className="border-t my-1" />
                          <button 
                            disabled={unit.ownerNames?.length > 0} title={unit.ownerNames?.length > 0 ? "A unit with owners cannot be deleted" : undefined}
                            onClick={() => { setConfirmDeleteId(unit.id); setActiveMenu(null); }} 
                            className="flex items-center w-full px-4 py-2 text-sm hover:bg-red-50 text-red-600 gap-2 disabled:text-gray-400 disabled:cursor-not-allowed disabled:hover:bg-transparent"
                          >
                            <Trash2 size={14} /> Delete
                          </button>
                        </div>
                      </>
                    )}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}