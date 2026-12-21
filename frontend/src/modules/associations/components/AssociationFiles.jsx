import FilesPanel from "./FilesPanel";

export default function AssociationFiles({ associationId, label }) {
  return <FilesPanel type="association" id={associationId} label={label} />;
}
