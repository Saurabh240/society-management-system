import { useEffect, useState } from "react";
import httpClient from "@/api/httpClient";

let cache = null; // { roleName, permissions } for this browser session

/**
 * The signed-in tenant user's menu permissions. `can(menu)` is true while loading, for admins
 * (permissions === null) and when the role has View on the menu - so a slow or failed call never
 * hides the navigation.
 */
export default function useMyAccess(role) {
  const restricted = role === "MANAGER" || role === "VIEWER";
  const [access, setAccess] = useState(cache);

  useEffect(() => {
    if (!restricted || cache) return;
    let alive = true;
    httpClient
      .get("/api/v1/tenant-roles/me")
      .then((res) => {
        cache = res.data?.data ?? res.data;
        if (alive) setAccess(cache);
      })
      .catch(() => {});
    return () => { alive = false; };
  }, [restricted]);

  const perms = restricted ? access?.permissions : null;
  const can = (menu, action = "view") => !perms || perms[menu]?.[action] === true;
  return { can, roleName: access?.roleName };
}

export const clearMyAccessCache = () => { cache = null; };
