
import { useState, useEffect, useRef } from "react";
import { useNavigate, useParams, useLocation } from "react-router-dom";
import { toast } from "react-toastify";
import { Plus, Trash2, Upload, X, FileText, Download } from "lucide-react";
import dayjs from "dayjs";

// UI Components
import Button from "@/components/ui/Button";
import Card from "@/components/ui/Card";
import Input from "@/components/ui/Input";
import Select from "@/components/ui/Select";
import AttachmentViewer from "@/shared/components/AttachmentViewer";

// APIs
import { 
  createBill, 
  updateBill, 
  getBillById, 
  getCoaList, 
  getVendors,
  uploadBillAttachment,
  getBillAttachments,
  downloadBillAttachment,
} from "../api/accountingApi";
import { getAssociations } from "@/modules/associations/associationApi";

export default function CreateBillPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const isEdit = !!id;

  const [loading, setLoading] = useState(false);
  const [vendorOptions, setVendorOptions] = useState([]);
  const [rawVendors, setRawVendors] = useState([]);
  const [associationOptions, setAssociationOptions] = useState([]);
  const [coaOptions, setCoaOptions] = useState([]);
  const [existingAttachments, setExistingAttachments] = useState([]);
  const [billMeta, setBillMeta] = useState({ status: "", amountPaid: 0 });

  // Vendor just created on the Add Vendor page (we are redirected back here with its id)
  const pendingVendorId = useRef(location.state?.newVendorId ? String(location.state.newVendorId) : null);
  const DRAFT_KEY = "billFormDraft";

  const [formData, setFormData] = useState({
    vendorId: "",
    associationId: "",
    billNumber: "", 
    issueDate: dayjs().format("YYYY-MM-DD"),
    dueDate: dayjs().format("YYYY-MM-DD"),
    memo: "",
    lineItems: [{ description: "", expenseAccountId: "", amount: 0 }],
  });

  const [attachments, setAttachments] = useState([]);
  const [viewing, setViewing] = useState(null);
  const closeViewer = () => { if (viewing?.url) URL.revokeObjectURL(viewing.url); setViewing(null); };

  const loadVendorsList = async () => {
    const vRes = await getVendors();
    const vendorList = vRes.data?.data || vRes.data?.content || (Array.isArray(vRes.data) ? vRes.data : []);
    setRawVendors(vendorList);
    setVendorOptions(vendorList.map(v => {
      const displayName = v.firstName && v.lastName 
        ? `${v.firstName} ${v.lastName}` 
        : "No Contact";

      return { 
        value: String(v.id), 
        label: v.companyName 
          ? `${v.companyName} (${displayName})` 
          : displayName
      };
    }));
    return vendorList;
  };

  // Load dropdowns
  useEffect(() => {
    const fetchDropdownData = async () => {
      try {
        const [, aRes, cRes] = await Promise.all([
          loadVendorsList(),
          getAssociations(),
          getCoaList("", "", 0, 100)
        ]);

        const associationList = aRes.data?.data || aRes.data?.content || []; 
        setAssociationOptions(associationList.map(a => ({ value: String(a.id), label: a.name })));

        // FE-10: Expense Account dropdown must show EXPENSES only
        const coaList = cRes.data?.content || cRes.data?.data || (Array.isArray(cRes.data) ? cRes.data : []);
        const expenseAccounts = coaList.filter(c => {
          const typeStr = (c.accountType || c.type || c.category || "").toUpperCase();
          return typeStr === "EXPENSES" || typeStr === "EXPENSE";
        });
        const optionsToUse = expenseAccounts.length > 0 ? expenseAccounts : coaList;
        setCoaOptions(optionsToUse.map(c => ({ 
          value: String(c.id), 
          label: `${c.accountCode ? c.accountCode + " - " : ""}${c.accountName}` 
        })));
      } catch {
        toast.error("Error loading form dependencies");
      }
    };
    fetchDropdownData();
  }, [isEdit]);

  // FE-08: Auto-fill Expense Account on vendor select
  const handleVendorSelect = (selectedVendorId) => {
    setFormData(prev => {
      const selectedVendor = rawVendors.find(v => String(v.id) === String(selectedVendorId));
      const savedExpenseId = typeof window !== "undefined" ? localStorage.getItem(`vendor_expense_account_${selectedVendorId}`) : null;

      let defaultCoaId = selectedVendor?.defaultExpenseAccountId || 
                         selectedVendor?.defaultExpenseAccount?.id || 
                         selectedVendor?.expenseAccountId || 
                         savedExpenseId || "";

      // Smart Fallback: Match vendor service category/name against available COA expense accounts if no explicit ID
      if (!defaultCoaId && selectedVendor && coaOptions.length > 0) {
        const cat = (selectedVendor.serviceCategory || selectedVendor.category || "").toLowerCase();
        const vName = (selectedVendor.companyName || `${selectedVendor.firstName || ""} ${selectedVendor.lastName || ""}`).toLowerCase();

        // 1. Try tokenized word matching first (e.g. "Plumbing" against "5200 - Plumbing")
        const searchTerms = [cat, vName].filter(Boolean);
        for (const term of searchTerms) {
          if (!term) continue;
          const words = term.split(/[\s,/]+/).filter(w => w.length >= 3 && !["services", "company", "inc", "llc", "corp", "group"].includes(w));
          for (const word of words) {
            const match = coaOptions.find(opt => opt.label.toLowerCase().includes(word));
            if (match) {
              defaultCoaId = match.value;
              break;
            }
          }
          if (defaultCoaId) break;
        }

        // 2. Category aliases fallback (strict keyword matching)
        if (!defaultCoaId) {
          if (cat.includes("plumb")) {
            const match = coaOptions.find(opt => opt.label.toLowerCase().includes("plumb"));
            if (match) defaultCoaId = match.value;
          } else if (cat.includes("secur")) {
            const match = coaOptions.find(opt => opt.label.toLowerCase().includes("secur"));
            if (match) defaultCoaId = match.value;
          } else if (cat.includes("landscap") || cat.includes("lawn")) {
            const match = coaOptions.find(opt => opt.label.toLowerCase().includes("landscap"));
            if (match) defaultCoaId = match.value;
          } else if (cat.includes("clean") || cat.includes("janitor")) {
            const match = coaOptions.find(opt => opt.label.toLowerCase().includes("clean") || opt.label.toLowerCase().includes("janitor"));
            if (match) defaultCoaId = match.value;
          } else if (cat.includes("utilit") || cat.includes("water") || cat.includes("electric") || cat.includes("trash")) {
            const match = coaOptions.find(opt => opt.label.toLowerCase().includes("utilit") || opt.label.toLowerCase().includes("water") || opt.label.toLowerCase().includes("electric") || opt.label.toLowerCase().includes("trash"));
            if (match) defaultCoaId = match.value;
          } else if (cat.includes("legal") || cat.includes("profession")) {
            const match = coaOptions.find(opt => opt.label.toLowerCase().includes("legal") || opt.label.toLowerCase().includes("profession"));
            if (match) defaultCoaId = match.value;
          }
        }
      }

      let updatedLineItems = [...prev.lineItems];
      if (defaultCoaId && updatedLineItems.length > 0) {
        updatedLineItems[0] = {
          ...updatedLineItems[0],
          expenseAccountId: String(defaultCoaId)
        };
      }
      return {
        ...prev,
        vendorId: selectedVendorId,
        lineItems: updatedLineItems
      };
    });
  };

  // Go to the full Add Vendor page; keep what was typed so it can be restored on return
  const goToAddVendor = () => {
    try {
      sessionStorage.setItem(DRAFT_KEY, JSON.stringify({ path: location.pathname, formData }));
    } catch { /* ignore */ }
    navigate("/dashboard/maintenance/add", { state: { returnTo: location.pathname } });
  };

  // Restore the draft after coming back from the Add Vendor page
  useEffect(() => {
    if (!pendingVendorId.current) return;
    try {
      const raw = sessionStorage.getItem(DRAFT_KEY);
      sessionStorage.removeItem(DRAFT_KEY);
      const draft = raw ? JSON.parse(raw) : null;
      if (draft && draft.path === location.pathname && draft.formData) {
        setFormData(draft.formData);
      }
    } catch { /* ignore */ }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Select the newly created vendor once the vendor list has loaded
  useEffect(() => {
    const vid = pendingVendorId.current;
    if (vid && rawVendors.some(v => String(v.id) === vid)) {
      pendingVendorId.current = null;
      handleVendorSelect(vid);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [rawVendors]);

  // Helper to safely format incoming date fields (handles string, array [YYYY, MM, DD], null, undefined)
  const parseDateField = (dateVal) => {
    if (!dateVal) return "";
    if (typeof dateVal === "string") return dateVal.split("T")[0];
    if (Array.isArray(dateVal) && dateVal.length >= 3) {
      const [y, m, d] = dateVal;
      return `${y}-${String(m).padStart(2, "0")}-${String(d).padStart(2, "0")}`;
    }
    return "";
  };

  // Load Bill for Edit
  useEffect(() => {
    if (!isEdit) return;
    const fetchBillDetail = async () => {
      try {
        setLoading(true);
        const [billRes, attachRes] = await Promise.all([
          getBillById(id),
          getBillAttachments(id).catch(() => ({ data: [] }))
        ]);
        const bill = billRes.data?.data || billRes.data || {}; 

        const mappedLineItems = Array.isArray(bill.lineItems) && bill.lineItems.length > 0
          ? bill.lineItems.map(item => ({
              id: item.id,
              description: item.description || "",
              expenseAccountId: item.expenseAccountId ? String(item.expenseAccountId) : (item.chartOfAccountId ? String(item.chartOfAccountId) : (item.expenseAccount?.id ? String(item.expenseAccount.id) : "")),
              amount: item.amount ?? 0,
            }))
          : [{ description: "", expenseAccountId: "", amount: 0 }];

        setBillMeta({ status: bill.status || "", amountPaid: Number(bill.amountPaid || 0) });

        setFormData({
          vendorId: bill.vendorId ? String(bill.vendorId) : "",
          associationId: bill.associationId ? String(bill.associationId) : "",
          billNumber: bill.billNumber || "",
          issueDate: parseDateField(bill.issueDate) || dayjs().format("YYYY-MM-DD"),
          dueDate: parseDateField(bill.dueDate) || "",
          memo: bill.memo || "",
          lineItems: mappedLineItems,
        });

        const rawList = attachRes.data?.data || attachRes.data?.content || (Array.isArray(attachRes.data) ? attachRes.data : []);
        setExistingAttachments(rawList);
      } catch (err) {
        console.error("Failed to load bill detail:", err);
        toast.error("Failed to load bill details");
        navigate("/dashboard/accounting/bills");
      } finally {
        setLoading(false);
      }
    };
    fetchBillDetail();
  }, [id, isEdit, navigate]);

  const _totalAmount = (formData.lineItems || []).reduce((acc, item) => acc + (parseFloat(item?.amount) || 0), 0);

  const handleInputChange = (e) => setFormData(p => ({ ...p, [e.target.name]: e.target.value }));
  
  const handleLineChange = (index, field, value) => {
    const updated = [...(formData.lineItems || [])];
    if (updated[index]) {
      updated[index] = { ...updated[index], [field]: value };
      setFormData(p => ({ ...p, lineItems: updated }));
    }
  };

  const onFileChange = (e) => {
    const files = Array.from(e.target.files);
    if (attachments.length + files.length > 5) return toast.error("Max 5 files allowed");
    setAttachments(prev => [...prev, ...files]);
  };



const handleSubmit = async (e) => {
  e.preventDefault();
  if (isEdit && billMeta.status === "PAID") {
    toast.error("This bill is fully paid and can no longer be edited.");
    return;
  }
  //validation
  for (const item of formData.lineItems) {
    const amt = Number(item.amount);

    if (isNaN(amt)) {
      toast.error("Invalid amount");
      return;
    }

    if (amt < 0) {
      toast.error("Amount cannot be negative");
      return;
    }

    if (amt === 0) {
      toast.error("Amount cannot be zero");
      return;
    }
  }
  if (isEdit && billMeta.amountPaid > 0) {
    const newTotal = formData.lineItems.reduce((sum, it) => sum + Number(it.amount || 0), 0);
    if (newTotal + 0.0001 < billMeta.amountPaid) {
      toast.error(`Bill total ($${newTotal.toFixed(2)}) cannot be less than the amount already paid ($${billMeta.amountPaid.toFixed(2)}).`);
      return;
    }
  }
   setLoading(true);
   try {
    const payload = {
      vendorId: Number(formData.vendorId),
      associationId: Number(formData.associationId),
      issueDate: formData.issueDate,
      dueDate: formData.dueDate,
      memo: formData.memo || "",
   
      lineItems: formData.lineItems.map(item => ({
        description: item.description,
        expenseAccountId: Number(item.expenseAccountId),
        amount: Number(item.amount)
      }))
    };

    console.log("Sending Payload:", payload); 

    let response;
    if (isEdit) {
      response = await updateBill(id, payload);
      toast.success("Bill updated successfully");
    } else {
      response = await createBill(payload);
      toast.success("Bill created successfully");
    }

  
    const newBillId = isEdit ? id : (response.data?.data?.id || response.data?.id || response.data?.data?.billId || response.data?.billId);
    
    const newFilesToUpload = attachments.filter(f => f instanceof File);
    if (newFilesToUpload.length > 0 && newBillId) {
      let uploadSuccessCount = 0;
      for (const file of newFilesToUpload) {
        try {
          await uploadBillAttachment(newBillId, file);
          uploadSuccessCount++;
        } catch (attachErr) {
          console.error("Failed to upload attachment:", file.name, attachErr);
          toast.error(`Failed to upload attachment "${file.name}": ${attachErr.response?.data?.message || "Upload error"}`);
        }
      }
      if (uploadSuccessCount > 0) {
        toast.success(`${uploadSuccessCount} attachment(s) uploaded successfully`);
      }
    }

    navigate("/dashboard/accounting/bills");
  } catch (err) {
    console.error("Submission Error:", err.response?.data);
    toast.error(err.response?.data?.message || "Operation failed");
  } finally {
    setLoading(false);
  }
};


  return (
    <div className="max-w-6xl mx-auto p-6">
      <div className="flex justify-between items-center mb-6">
        <h2 className="text-2xl font-bold text-gray-900">
          {isEdit ? "Edit Bill" : "Create Bill"}
        </h2>
      </div>

      {isEdit && billMeta.status === "PAID" && (
        <div className="mb-4 p-3 rounded-lg border border-amber-300 bg-amber-50 text-sm text-amber-900">
          This bill is fully paid (${billMeta.amountPaid.toFixed(2)}) and can no longer be edited.
        </div>
      )}
      {isEdit && billMeta.status !== "PAID" && billMeta.amountPaid > 0 && (
        <div className="mb-4 p-3 rounded-lg border border-blue-200 bg-blue-50 text-sm text-blue-900">
          ${billMeta.amountPaid.toFixed(2)} has already been paid on this bill. You can change the line items,
          dates and memo, but the new total cannot be lower than the amount paid, and the vendor and association
          are locked. Payments already recorded are not changed.
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-6">
        <Card className="p-6">
          {/* Header Info */}
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-5 gap-4 mb-8">
            <div className="space-y-1">
              <div className="flex justify-between items-center">
                <label className="block text-sm font-medium text-gray-700">Vendor <span className="text-red-500">*</span></label>
                <button
                  type="button"
                  onClick={goToAddVendor}
                  className="text-xs text-blue-700 hover:underline font-semibold flex items-center gap-0.5"
                >
                  <Plus size={12} /> Add Vendor
                </button>
              </div>
              <Select
                name="vendorId"
                required
                disabled={isEdit && billMeta.amountPaid > 0}
                options={[
                  { value: "", label: "-- Select Vendor --" },
                  { value: "__ADD_NEW__", label: "+ Add New Vendor..." },
                  ...vendorOptions
                ]}
                value={formData.vendorId}
                onChange={(e) => {
                  if (e.target.value === "__ADD_NEW__") {
                    goToAddVendor();
                  } else {
                    handleVendorSelect(e.target.value);
                  }
                }}
              />
            </div>
            <Select
              label="Association"
              name="associationId"
              required
              disabled={isEdit && billMeta.amountPaid > 0}
              options={associationOptions}
              value={formData.associationId}
              onChange={(e) => setFormData(p => ({...p, associationId: e.target.value}))}
            />
            <Input
              label="Bill Number"
              name="billNumber"
              required
             value={isEdit ? formData.billNumber : "Auto-Generated"}
              disabled
            />
            <Input label="Issue Date" name="issueDate" type="date" required value={formData.issueDate} onChange={handleInputChange} />
            <Input label="Due Date" name="dueDate" type="date" required value={formData.dueDate} onChange={handleInputChange} />
          </div>

          {/* Line Items Table */}
          <div className="border border-gray-200 rounded-xl overflow-visible mb-6">
            <table className="w-full">
              <thead className="bg-gray-50 border-b border-gray-200">
                <tr>
                  <th className="p-4 text-xs font-bold text-gray-600 uppercase">Description</th>
                  <th className="p-4 text-xs font-bold text-gray-600 uppercase w-64">Expense Account</th>
                  <th className="p-4 text-xs font-bold text-gray-600 uppercase text-right w-40">Amount</th>
                  <th className="p-4 w-12"></th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {(formData.lineItems || []).map((item, index) => (
                  <tr key={index}>
                    <td className="p-3">
                      <input
                        className="w-full p-2 text-sm border border-gray-300 rounded focus:ring-1 focus:ring-blue-900 outline-none"
                        placeholder="Description of expense"
                        value={item.description || ""}
                        onChange={(e) => handleLineChange(index, "description", e.target.value)}
                        required
                      />
                    </td>
                    <td className="p-3">
                      <Select
                        options={[{ value: "", label: "-- Expense Account --" }, ...coaOptions]}
                        value={item.expenseAccountId ? String(item.expenseAccountId) : ""}
                        onChange={(e) => handleLineChange(index, "expenseAccountId", e.target.value)}
                        required
                      />
                    </td>
                   
                    <td className="p-3 text-right">
                      <input
                        type="number"
                        step="0.01"
                        min="0"
                        className="w-full p-2 text-sm border border-gray-300 rounded text-right focus:ring-1 focus:ring-blue-900 outline-none"
                        value={item.amount ?? ""}
                        onChange={(e) => handleLineChange(index, "amount", e.target.value)}
                        required
                      />
                    </td>
                    <td className="p-3 text-center">
                      <button
                        type="button"
                        className="text-gray-400 hover:text-red-500"
                        onClick={() => setFormData(p => ({ ...p, lineItems: p.lineItems.filter((_, i) => i !== index) }))}
                        disabled={formData.lineItems.length === 1}
                      >
                        <Trash2 size={18} />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            <div className="p-4 bg-gray-50/50">
              <Button 
                type="button" 
                variant="outline" 
                size="sm" 
                onClick={() => setFormData(p => ({ ...p, lineItems: [...p.lineItems, { description: "", expenseAccountId: "", amount: 0 }] }))}
              >
                <Plus size={16} className="mr-2" /> Add Line Item
              </Button>
            </div>
          </div>

          {/* Notes & Attachments */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-8">
            <div className="space-y-2">
              <label className="text-sm font-semibold text-gray-700">Memo / Internal Notes</label>
              <textarea
                name="memo"
                rows="4"
                className="w-full border border-gray-300 rounded-lg p-3 focus:ring-1 focus:ring-blue-900 outline-none"
                placeholder="Add any additional details here..."
                value={formData.memo}
                onChange={handleInputChange}
              />
            </div>

            <div className="space-y-2">
              <label className="text-sm font-semibold text-gray-700">Attachments</label>
              <div className="border-2 border-dashed border-gray-300 rounded-xl p-6 flex flex-col items-center bg-gray-50 hover:bg-gray-100 transition relative">
                <input 
                  type="file" multiple 
                  className="absolute inset-0 opacity-0 cursor-pointer" 
                  onChange={onFileChange}
                  accept=".pdf,.png,.jpg,.jpeg"
                />
                <Upload className="text-blue-900 mb-2" size={24} />
                <p className="text-xs text-gray-500">PDF, JPG, PNG up to 5MB</p>
              <AttachmentViewer viewing={viewing} onClose={closeViewer} />
              </div>

              <div className="mt-4 space-y-2">
                {(existingAttachments || []).map((att, i) => (
                  <div key={`existing-${i}`} className="flex items-center justify-between bg-blue-50/70 border border-blue-200 rounded-lg p-2 px-3 shadow-sm">
                    <div className="flex items-center gap-2 overflow-hidden">
                      <FileText size={16} className="text-blue-700 shrink-0" />
                      <span className="text-xs font-medium text-blue-900 truncate">
                        {att.fileName || att.originalName || att.name || `Attachment ${i + 1}`}
                      </span>
                    </div>
                    <button
                      type="button"
                      onClick={async () => {
                        const fileName = att.originalFilename || att.fileName || att.originalName || att.name || "attachment";
                        const targetBillId = id || att.billId;

                        try {
                          if (att.id && targetBillId) {
                            const res = await downloadBillAttachment(targetBillId, att.id);
                            const contentType = att.contentType || res.headers["content-type"] || "application/octet-stream";
                            const blob = new Blob([res.data], { type: contentType });
                            setViewing({ name: fileName, type: contentType, url: URL.createObjectURL(blob) });
                            return;
                          }

                          const rawUrl = att.fileUrl || att.url || att.downloadUrl || att.fileDownloadUri || att.filePath || att.path;
                          if (rawUrl && (rawUrl.startsWith("blob:") || rawUrl.startsWith("data:"))) {
                            const a = document.createElement("a");
                            a.href = rawUrl;
                            a.download = fileName;
                            document.body.appendChild(a);
                            a.click();
                            document.body.removeChild(a);
                            return;
                          }
                          
                          toast.info(`Attachment "${fileName}" is attached to this bill.`);
                        } catch (err) {
                          console.error("Attachment download error:", err);
                          toast.error(`Failed to download ${fileName}`);
                        }
                      }}
                      className="text-xs text-blue-700 hover:underline font-semibold bg-blue-100 px-2.5 py-1 rounded cursor-pointer flex items-center gap-1"
                    >
                      <Download size={13} /> View
                    </button>
                  </div>
                ))}
                {attachments.map((file, i) => (
                  <div key={`new-${i}`} className="flex items-center justify-between bg-white border border-gray-200 rounded-lg p-2 px-3 shadow-sm">
                    <div className="flex items-center gap-2 overflow-hidden">
                      <FileText size={16} className="text-blue-700 shrink-0" />
                      <button type="button" className="text-xs text-blue-800 hover:underline truncate"
                        onClick={() => setViewing({ name: file.name, type: file.type, url: URL.createObjectURL(file) })}>{file.name}</button>
                    </div>
                    <button type="button" onClick={() => setAttachments(attachments.filter((_, idx) => idx !== i))}>
                      <X size={14} className="text-gray-400 hover:text-red-500" />
                    </button>
                  </div>
                ))}
              </div>
            </div>
          </div>

          <div className="flex justify-end gap-3 mt-10 pt-6 border-t border-gray-100">
            <Button variant="outline" onClick={() => navigate("/dashboard/accounting/bills")}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" className="min-w-140px" loading={loading} disabled={isEdit && billMeta.status === "PAID"}>
              {isEdit ? "Update Bill" : "Create Bill"}
            </Button>
          </div>
        </Card>
      </form>

    </div>
  );
}
