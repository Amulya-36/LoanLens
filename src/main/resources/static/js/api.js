// ---------- Where we keep the login information (in the browser) ----------
// localStorage is a small key/value store inside the browser. It survives page reloads.
// Trade-off: simple, but a script injected into the page could read it. That is why the
// pages must never put server text into the page with innerHTML (we use textContent).
const KEYS = {
    access: "accessToken",     // short-lived token (15 minutes) sent with every API call
    refresh: "refreshToken",   // long-lived token (7 days), used only to get a new access token
    username: "username",
    role: "role"               // CUSTOMER or OFFICER: decides which page the user sees
};

// Store everything the login or refresh response gave us
function saveSession(auth) {
    localStorage.setItem(KEYS.access, auth.accessToken);
    localStorage.setItem(KEYS.refresh, auth.refreshToken);
    localStorage.setItem(KEYS.username, auth.username);
    localStorage.setItem(KEYS.role, auth.role);
}

function clearSession() {
    Object.values(KEYS).forEach((key) => localStorage.removeItem(key));
}

// ---------- Plain POST without a token (login, register, refresh, logout) ----------
function postJson(url, data) {
    return fetch(url, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(data)
    });
}

// ---------- Turn an error response into text a person can read ----------
// Our GlobalExceptionHandler returns JSON like {"message": "...", "fieldErrors": {...}}.
// A 401 or 403 produced by the security filter has NO body, so reading JSON can fail.
async function readError(res) {
    try {
        const body = await res.json();
        if (body.fieldErrors) {
            return Object.entries(body.fieldErrors)
                .map(([field, msg]) => field + ": " + msg)
                .join(" | ");
        }
        return body.message || "Request failed (" + res.status + ")";
    } catch (e) {
        if (res.status === 401) return "Please log in again";
        if (res.status === 403) return "You do not have permission to do this";
        return "Request failed (" + res.status + ")";
    }
}

// ---------- Show a message in the <div id="message"> ----------
function showMessage(text, type = "danger") {      // type: "danger" (red) or "success" (green)
    const box = document.getElementById("message");
    box.innerHTML = "";                              // remove the old message
    const alert = document.createElement("div");
    alert.className = "alert alert-" + type;
    alert.textContent = text;                        // textContent, never innerHTML: safe against injected HTML
    box.appendChild(alert);
}

// ---------- Ask for a new access token using the refresh token ----------
// async function refreshAccessToken() {
//     const refreshToken = localStorage.getItem(KEYS.refresh);
//     if (!refreshToken) return false;
//     const res = await postJson("/auth/refresh", { refreshToken });
//     if (!res.ok) return false;                       // refresh token expired or invalid
//     saveSession(await res.json());                   // the server rotates it: we get a NEW pair
//     return true;
// }
// ---------- Ask for a new access token using the refresh token ----------
let refreshInFlight = null;     // the refresh that is running right now, if any

async function doRefresh() {
    const refreshToken = localStorage.getItem(KEYS.refresh);
    if (!refreshToken) return false;
    const res = await postJson("/auth/refresh", { refreshToken });
    if (!res.ok) return false;                       // refresh token expired or invalid
    saveSession(await res.json());                   // the server rotates it: we get a NEW pair
    return true;
}

// Several calls can get a 401 at the same moment. They must share ONE refresh,
// because the server deletes the old refresh token as soon as it is used.
function refreshAccessToken() {
    if (!refreshInFlight) {
        refreshInFlight = doRefresh().finally(() => { refreshInFlight = null; });
    }
    return refreshInFlight;
}

// ---------- The call every protected page will use ----------
// 1. adds "Authorization: Bearer <token>"
// 2. if the server answers 401 (token expired), refreshes once and retries
// 3. if that fails too, the user is logged out and sent to the login page
async function apiFetch(url, options = {}, canRetry = true) {
    const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
    const token = localStorage.getItem(KEYS.access);
    if (token) headers["Authorization"] = "Bearer " + token;

    const res = await fetch(url, { ...options, headers });

    if (res.status === 401 && canRetry && (await refreshAccessToken())) {
        return apiFetch(url, options, false);          // retry ONCE with the new token
    }
    if (res.status === 401) {
        clearSession();
        window.location.href = "/index.html";
    }
    return res;
}

// ---------- Protected pages call this first ----------
function requireRole(expectedRole) {
    if (!localStorage.getItem(KEYS.access) || localStorage.getItem(KEYS.role) !== expectedRole) {
        window.location.href = "/index.html";
    }
}

// ---------- Log out: tell the server to delete the refresh token, then forget everything ----------
async function logout() {
    const refreshToken = localStorage.getItem(KEYS.refresh);
    if (refreshToken) {
        try { await postJson("/auth/logout", { refreshToken }); } catch (e) { /* ignore: we log out anyway */ }
    }
    clearSession();
    window.location.href = "/index.html";
}
// =====================================================================
//  Helpers shared by the customer and officer pages
// =====================================================================

// 120000 -> "₹1,20,000.00". Shows "-" when the server did not send the value.
const money = (value) =>
    (value === undefined || value === null)
        ? "-"
        : new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" }).format(value);

const formatDate = (value) => value ? new Date(value).toLocaleString("en-IN") : "-";

// Show a message and scroll up so the user sees it
function notify(text, type = "danger") {
    showMessage(text, type);
    window.scrollTo({ top: 0, behavior: "smooth" });
}

// Builds <tag class="...">text</tag>. textContent (not innerHTML) keeps server text from
// being treated as HTML, which is what protects the page from injected scripts.
function el(tag, text, className) {
    const node = document.createElement(tag);
    if (text !== undefined && text !== null) node.textContent = text;
    if (className) node.className = className;
    return node;
}

// Disables the button while a request runs (no double submits) and reports network errors
async function whileBusy(button, action) {
    document.getElementById("message").replaceChildren();   // start every action with a clean message area
    button.disabled = true;
    try {
        await action();
    } catch (e) {
        notify("Something went wrong. Is the application running?");
    } finally {
        button.disabled = false;
    }
}

// Badge colours for the application status
// Badge styles for the application status (defined in style.css)
const STATUS_CLASS = { PENDING: "status-pending", APPROVED: "status-approved", REJECTED: "status-rejected" };