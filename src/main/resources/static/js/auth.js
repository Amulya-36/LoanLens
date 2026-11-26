// ---------- LOGIN ----------
document.getElementById("loginForm").addEventListener("submit", async (event) => {
    event.preventDefault();                          // stop the browser from reloading the page

    try {
        const res = await postJson("/auth/login", {
            username: document.getElementById("loginUsername").value.trim(),
            password: document.getElementById("loginPassword").value
        });
        if (!res.ok) {
            showMessage(await readError(res));           // e.g. "Invalid username or password"
            return;
        }
        const auth = await res.json();                 // {accessToken, refreshToken, tokenType, username, role}
        saveSession(auth);
        // Officers and customers see different pages, so the role in the response decides
        window.location.href = auth.role === "OFFICER" ? "/officer.html" : "/customer.html";
    } catch (e) {
        showMessage("Cannot reach the server. Is the application running?");
    }
});

// ---------- REGISTER ----------
document.getElementById("registerForm").addEventListener("submit", async (event) => {
    event.preventDefault();

    try {
        const username = document.getElementById("regUsername").value.trim();
        const res = await postJson("/auth/register", {
            username: username,
            email: document.getElementById("regEmail").value.trim(),
            password: document.getElementById("regPassword").value
        });
        if (!res.ok) {
            showMessage(await readError(res));           // e.g. "Username already taken"
            return;
        }
        showMessage("Account created. You can log in now.", "success");
        event.target.reset();
        document.getElementById("loginUsername").value = username;   // save the user some typing
        bootstrap.Tab.getOrCreateInstance(document.getElementById("login-tab")).show();
    } catch (e) {
        showMessage("Cannot reach the server. Is the application running?");
    }
});