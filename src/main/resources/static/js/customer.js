// ---------- Page guard and header ----------
requireRole("CUSTOMER");                           // anyone else is sent to the login page
// document.getElementById("welcome").textContent = "Welcome, " + localStorage.getItem(KEYS.username);
const username = localStorage.getItem(KEYS.username) || "?";   // "?" is a fallback if nothing is stored
document.getElementById("welcome").textContent = "Welcome, " + username;
document.getElementById("avatar").textContent = username.charAt(0).toUpperCase();   // first letter, capitalised
document.getElementById("logoutBtn").addEventListener("click", logout);
// A message belongs to the tab where it was created, so clear it when the user clicks another tab.
// We listen for "click" (a real person) and not "shown.bs.tab", because the Apply code also
// switches tabs by itself and must keep its green "Application submitted" message.
document.querySelectorAll(".side-nav .nav-link").forEach((button) => {
    button.addEventListener("click", () => document.getElementById("message").replaceChildren());
});

// The budget bar needs the income, so we remember it when the profile is loaded or saved
let profileIncome = null;
// =====================================================================
//  1. PROFILE
// =====================================================================

async function loadProfile() {
    const res = await apiFetch("/api/customer/profile");
    if (!res.ok) {
        // A new customer has no profile yet: the server answers 400 "Please complete your customer profile first"
        notify(await readError(res), "info");
        return;
    }
    const p = await res.json();
    profileIncome = Number(p.monthlyIncome);
    document.getElementById("fullName").value = p.fullName;
    document.getElementById("age").value = p.age;
    document.getElementById("monthlyIncome").value = p.monthlyIncome;
    document.getElementById("employmentType").value = p.employmentType;
    document.getElementById("existingEmi").value = p.existingEmi;
}

document.getElementById("profileForm").addEventListener("submit", (event) => {
    event.preventDefault();
    whileBusy(event.submitter, async () => {
        const res = await apiFetch("/api/customer/profile", {
            method: "PUT",                               // PUT = create it, or replace the saved one
            body: JSON.stringify({
                fullName: document.getElementById("fullName").value.trim(),
                age: Number(document.getElementById("age").value),
                monthlyIncome: Number(document.getElementById("monthlyIncome").value),
                employmentType: document.getElementById("employmentType").value,
                existingEmi: Number(document.getElementById("existingEmi").value)
            })
        });
        if (!res.ok) { notify(await readError(res)); return; }
        profileIncome = Number(document.getElementById("monthlyIncome").value);
        notify("Profile saved.", "success");
    });
});

// =====================================================================
//  2. LOAN PRODUCTS, ELIGIBILITY CHECK, APPLY
// =====================================================================

let products = [];                                 // the list fetched from /api/products

async function loadProducts() {
    const res = await apiFetch("/api/products");
    if (!res.ok) { notify(await readError(res)); return; }
    products = await res.json();

    const select = document.getElementById("product");
    select.replaceChildren();                        // empty the dropdown
    const hasProducts = products.length > 0;
    document.getElementById("checkBtn").disabled = !hasProducts;
    document.getElementById("applyBtn").disabled = !hasProducts;

    if (!hasProducts) {
        select.appendChild(el("option", "No loan products yet"));
        document.getElementById("productInfo").textContent = "An officer must create a loan product first.";
        return;
    }
    products.forEach((p) => {
        const option = el("option", p.name);
        option.value = p.id;                           // what the server needs: the product id
        select.appendChild(option);
    });
    showProductInfo();
}

// Show the limits of the selected product under the dropdown
// Show the limits of the selected product under the dropdown
function showProductInfo() {
    const p = products.find((x) => String(x.id) === document.getElementById("product").value);
    if (!p) return;
    const info = document.getElementById("productInfo");
    info.replaceChildren();
    [
        ["Interest", p.interestRate + "% a year"],
        ["Amount", money(p.minAmount) + " to " + money(p.maxAmount)],
        ["Tenure", p.minTenureMonths + " to " + p.maxTenureMonths + " months"],
        ["Minimum credit score", p.minCreditScore]
    ].forEach(([label, value]) => {
        const item = el("div", null, "spec");
        item.append(el("span", label, "spec-label"), el("span", value, "spec-value"));
        info.appendChild(item);
    });
}
document.getElementById("product").addEventListener("change", showProductInfo);

// What both "check" and "apply" send: the same three values the backend's LoanApplyRequest expects
function loanRequestBody() {
    return JSON.stringify({
        productId: Number(document.getElementById("product").value),
        amount: Number(document.getElementById("amount").value),
        tenureMonths: Number(document.getElementById("tenure").value)
    });
}

// Draws the EMI budget bar: what you already pay, plus this loan, against half of your income.
// The 0.5 is for the drawing only. The server decides who is eligible.
function renderBudget(r) {
    if (!profileIncome) return null;                     // no profile saved yet, so nothing to draw
    const limit = profileIncome * 0.5;
    const committed = Number(r.committedEmi);
    const added = Number(r.emi);
    const total = committed + added;
    const scale = Math.max(profileIncome, total);        // the bar is as wide as the income (or the EMIs, if larger)
    const pct = (value) => (value / scale * 100) + "%";

    const wrap = el("div", null, "budget" + (total > limit ? " over" : ""));

    const bar = el("div", null, "budget-bar");
    const track = el("div", null, "budget-track");
    const segCommitted = el("span", null, "budget-seg committed");
    const segAdded = el("span", null, "budget-seg added");
    track.append(segCommitted, segAdded);
    const marker = el("span", null, "budget-limit");
    marker.style.left = pct(limit);
    marker.appendChild(el("span", "Limit " + money(limit), "budget-limit-label"));
    bar.append(track, marker);
    wrap.appendChild(bar);

    // Widths start at 0 and grow, so the bar animates once, in answer to the click
    requestAnimationFrame(() => requestAnimationFrame(() => {
        segCommitted.style.width = pct(committed);
        segAdded.style.width = pct(added);
    }));

    const legend = el("ul", null, "budget-legend");
    [["committed", "Already committed", committed], ["added", "This loan", added]].forEach(([cls, label, value]) => {
        const item = document.createElement("li");
        item.append(el("i", null, "swatch " + cls), document.createTextNode(label + " " + money(value)));
        legend.appendChild(item);
    });
    wrap.appendChild(legend);

    const gap = Math.abs(limit - total);
    wrap.appendChild(el("p",
        money(total) + " a month in total, " + money(gap) + (total > limit ? " over" : " under") +
        " your limit of " + money(limit) + ".", "budget-note"));
    return wrap;
}

// One line of the result: label on the left, value on the right
function addFact(list, label, value) {
    list.appendChild(el("dt", label));
    list.appendChild(el("dd", value));
}

function renderResult(r) {
    const product = products.find((x) => String(x.id) === document.getElementById("product").value);
    const card = el("section", null, "result " + (r.eligible ? "result-ok" : "result-no"));
    card.appendChild(el("h2", r.eligible ? "You are eligible for this loan" : "Not eligible for this loan yet", "result-title"));

    const budget = renderBudget(r);
    if (budget) card.appendChild(budget);

    const facts = el("dl", null, "facts");
    addFact(facts, "Credit score",
        product ? r.creditScore + " (this product needs " + product.minCreditScore + ")" : r.creditScore);
    addFact(facts, "EMI for this loan", money(r.emi));
    addFact(facts, "Amount your income can support", money(r.maxAffordableAmount));
    addFact(facts, "Most you can apply for on this product", money(r.maxEligibleAmount));
    card.appendChild(facts);

    // The reasons come from the backend: one sentence per broken rule
    if (r.reasons && r.reasons.length > 0) {
        card.appendChild(el("h3", "What is blocking this loan", "reasons-title"));
        const list = el("ul", null, "reasons");
        r.reasons.forEach((reason) => list.appendChild(el("li", reason)));
        card.appendChild(list);
    }
    document.getElementById("result").replaceChildren(card);
}

document.getElementById("checkBtn").addEventListener("click", (event) => {
    if (!document.getElementById("loanForm").reportValidity()) return;   // browser checks required fields
    whileBusy(event.target, async () => {
        const res = await apiFetch("/api/loans/eligibility", { method: "POST", body: loanRequestBody() });
        if (!res.ok) { notify(await readError(res)); return; }  // e.g. 400 "Please complete your customer profile first"
        renderResult(await res.json());                // "not eligible" is still a normal 200 answer
    });
});

document.getElementById("applyBtn").addEventListener("click", (event) => {
    if (!document.getElementById("loanForm").reportValidity()) return;
    whileBusy(event.target, async () => {
        const res = await apiFetch("/api/loans/apply", { method: "POST", body: loanRequestBody() });
        // The server checks eligibility again, so a "no" arrives here as 400 "Not eligible: ..."
        if (!res.ok) { notify(await readError(res)); return; }
        notify("Application submitted. An officer will review it.", "success");
        document.getElementById("result").replaceChildren();
        await loadApplications();
        bootstrap.Tab.getOrCreateInstance(document.getElementById("apps-tab")).show();
    });
});

// =====================================================================
//  3. MY APPLICATIONS
// =====================================================================

async function loadApplications() {
    const res = await apiFetch("/api/loans/my");
    if (!res.ok) { notify(await readError(res)); return; }
    const apps = await res.json();
    // Summary cards: count how many applications have each status
    const countOf = (status) => apps.filter((a) => a.status === status).length;
    document.getElementById("statTotal").textContent = apps.length;
    document.getElementById("statPending").textContent = countOf("PENDING");
    document.getElementById("statApproved").textContent = countOf("APPROVED");

    const body = document.getElementById("appsBody");
    body.replaceChildren();
    document.getElementById("noApps").classList.toggle("d-none", apps.length > 0);

    apps.forEach((a) => {
        const row = document.createElement("tr");
        row.appendChild(el("td", a.id ?? "-"));
        row.appendChild(el("td", a.productName ?? "-"));
        row.appendChild(el("td", money(a.requestedAmount)));
        row.appendChild(el("td", a.tenureMonths ?? "-"));

        const statusCell = document.createElement("td");
        statusCell.appendChild(el("span", a.status, "badge " + (STATUS_CLASS[a.status] || "bg-secondary")));
        row.appendChild(statusCell);

        row.appendChild(el("td", formatDate(a.appliedAt)));
        row.appendChild(el("td", a.officerRemarks || "-"));
        body.appendChild(row);
    });
}

// Reload the list whenever the tab is opened, so a decision made by an officer shows up
document.getElementById("apps-tab").addEventListener("shown.bs.tab", () => {
    loadApplications().catch(() => notify("Cannot reach the server."));
});

// ---------- Start: load everything one after the other ----------
(async function init() {
    try {
        await loadProfile();
        await loadProducts();
        await loadApplications();
    } catch (e) {
        notify("Cannot reach the server. Is the application running?");
    }
})();