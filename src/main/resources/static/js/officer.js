// ---------- Page guard and header ----------
requireRole("OFFICER");                            // customers and visitors are sent to the login page
document.getElementById("welcome").textContent = "Officer: " + localStorage.getItem(KEYS.username);
document.getElementById("logoutBtn").addEventListener("click", logout);

// =====================================================================
//  APPLICATIONS
// =====================================================================

async function loadApplications() {
    const status = document.getElementById("statusFilter").value;
    const res = await apiFetch("/officer/applications?status=" + encodeURIComponent(status));
    if (!res.ok) { notify(await readError(res)); return; }
    const apps = await res.json();

    const body = document.getElementById("appsBody");
    body.replaceChildren();
    document.getElementById("noApps").classList.toggle("d-none", apps.length > 0);

    apps.forEach((a) => {
        const row = document.createElement("tr");
        row.appendChild(el("td", a.id));
        row.appendChild(el("td", a.customerName));
        row.appendChild(el("td", a.productName));
        row.appendChild(el("td", money(a.requestedAmount)));
        row.appendChild(el("td", a.tenureMonths));

        const statusCell = document.createElement("td");
        statusCell.appendChild(el("span", a.status, "badge " + (STATUS_CLASS[a.status] || "bg-secondary")));
        row.appendChild(statusCell);

        row.appendChild(el("td", formatDate(a.appliedAt)));
        row.appendChild(el("td", formatDate(a.reviewedAt)));
        row.appendChild(el("td", a.officerRemarks || "-"));

        // Only a pending application can still be decided: the server refuses the others
        const actions = document.createElement("td");
        if (a.status === "PENDING") {
            const approve = el("button", "Approve", "btn btn-success btn-sm me-1");
            approve.addEventListener("click", () => openReview(a, "APPROVED"));
            const reject = el("button", "Reject", "btn btn-outline-danger btn-sm");
            reject.addEventListener("click", () => openReview(a, "REJECTED"));
            actions.append(approve, reject);
        }
        row.appendChild(actions);
        body.appendChild(row);
    });
}

document.getElementById("statusFilter").addEventListener("change", () => {
    loadApplications().catch(() => notify("Cannot reach the server."));
});
document.getElementById("refreshBtn").addEventListener("click", () => {
    loadApplications().catch(() => notify("Cannot reach the server."));
});

// ---------- The review dialog ----------

const reviewModal = new bootstrap.Modal(document.getElementById("reviewModal"));
const remarksBox = document.getElementById("reviewRemarks");
let reviewTarget = null;                           // which application, and which decision

function openReview(app, decision) {
    reviewTarget = { id: app.id, decision: decision };
    const approving = decision === "APPROVED";

    document.getElementById("reviewTitle").textContent =
        (approving ? "Approve" : "Reject") + " application #" + app.id;
    document.getElementById("reviewSummary").textContent =
        app.customerName + " · " + app.productName + " · " + money(app.requestedAmount) +
        " over " + app.tenureMonths + " months";
    document.getElementById("remarksLabel").textContent =
        approving ? "Remarks (optional)" : "Remarks (required when rejecting)";

    const confirm = document.getElementById("reviewConfirm");
    confirm.textContent = approving ? "Approve" : "Reject";
    confirm.className = "btn " + (approving ? "btn-success" : "btn-danger");

    remarksBox.value = "";
    remarksBox.classList.remove("is-invalid");
    reviewModal.show();
}

document.getElementById("reviewConfirm").addEventListener("click", (event) => {
    const remarks = remarksBox.value.trim();

    // The server enforces this too. Checking here only saves the officer a round trip.
    if (reviewTarget.decision === "REJECTED" && remarks === "") {
        remarksBox.classList.add("is-invalid");
        return;
    }

    whileBusy(event.target, async () => {
        const res = await apiFetch("/officer/applications/" + reviewTarget.id + "/review", {
            method: "PUT",
            body: JSON.stringify({
                decision: reviewTarget.decision,           // "APPROVED" or "REJECTED": the backend enum names
                remarks: remarks === "" ? null : remarks
            })
        });
        reviewModal.hide();

        if (!res.ok) {
            // e.g. "Cannot approve: Total EMIs would exceed 50% of monthly income"
            // or   "Application is already APPROVED" (another officer was faster)
            notify(await readError(res));
        } else {
            notify("Application #" + reviewTarget.id + " " +
                (reviewTarget.decision === "APPROVED" ? "approved." : "rejected."), "success");
        }
        await loadApplications();                      // the table always reflects the latest state
    });
});

// =====================================================================
//  LOAN PRODUCTS
// =====================================================================

async function loadProducts() {
    const res = await apiFetch("/api/products");
    if (!res.ok) { notify(await readError(res)); return; }
    const products = await res.json();

    const body = document.getElementById("productsBody");
    body.replaceChildren();
    products.forEach((p) => {
        const row = document.createElement("tr");
        row.appendChild(el("td", p.id));
        row.appendChild(el("td", p.name));
        row.appendChild(el("td", p.interestRate + "%"));
        row.appendChild(el("td", money(p.minAmount) + " to " + money(p.maxAmount)));
        row.appendChild(el("td", p.minTenureMonths + " to " + p.maxTenureMonths));
        row.appendChild(el("td", p.minCreditScore));
        body.appendChild(row);
    });
}

document.getElementById("productForm").addEventListener("submit", (event) => {
    event.preventDefault();
    whileBusy(event.submitter, async () => {
        const res = await apiFetch("/api/products", {
            method: "POST",
            body: JSON.stringify({
                name: document.getElementById("pName").value.trim(),
                interestRate: Number(document.getElementById("pRate").value),
                minAmount: Number(document.getElementById("pMinAmount").value),
                maxAmount: Number(document.getElementById("pMaxAmount").value),
                minTenureMonths: Number(document.getElementById("pMinTenure").value),
                maxTenureMonths: Number(document.getElementById("pMaxTenure").value),
                minCreditScore: Number(document.getElementById("pScore").value)
            })
        });
        // 400 examples: "Loan product already exists: ...", "minAmount cannot exceed maxAmount"
        if (!res.ok) { notify(await readError(res)); return; }
        notify("Loan product created.", "success");
        event.target.reset();
        await loadProducts();
    });
});

// ---------- Start ----------
(async function init() {
    try {
        await loadApplications();
        await loadProducts();
    } catch (e) {
        notify("Cannot reach the server. Is the application running?");
    }
})();