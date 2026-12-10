const loginForm = document.getElementById("loginForm");
const loginMessage = document.getElementById("loginMessage");
const loginSubmit = document.getElementById("loginSubmit");

async function submitLogin(email, password) {
    loginMessage.hidden = true;
    loginSubmit.disabled = true;
    loginSubmit.textContent = ShopShip.t("Signing in…");
    try {
        const user = await ShopShip.api("/api/auth/login", {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify({email, password})
        });
        const next = new URLSearchParams(location.search).get("next");
        const safeNext = next && (next.startsWith("/pages/") || /^[a-z0-9_-]+\.html(?:[?#].*)?$/i.test(next))
            ? next
            : null;
        location.assign(safeNext || (user.role === "ADMIN" ? "dashboard.html" : "customer.html"));
    } catch (error) {
        loginMessage.textContent = ShopShip.t(error.message);
        loginMessage.hidden = false;
        loginSubmit.disabled = false;
        loginSubmit.textContent = `${ShopShip.t("Sign in")} →`;
    }
}

loginForm.addEventListener("submit", event => {
    event.preventDefault();
    const values = new FormData(loginForm);
    submitLogin(String(values.get("email") || "").trim(), String(values.get("password") || ""));
});

document.getElementById("adminDemo").addEventListener("click", () => {
    document.getElementById("loginEmail").value = "admin@prodavnica.ba";
    document.getElementById("loginPassword").value = "admin123";
    submitLogin("admin@prodavnica.ba", "admin123");
});
document.getElementById("userDemo").addEventListener("click", () => {
    document.getElementById("loginEmail").value = "korisnik@prodavnica.ba";
    document.getElementById("loginPassword").value = "korisnik123";
    submitLogin("korisnik@prodavnica.ba", "korisnik123");
});
document.getElementById("loginLanguage").addEventListener("click", () => {
    const next = localStorage.getItem("shopship-language") === "BS" ? "EN" : "BS";
    localStorage.setItem("shopship-language", next);
    location.reload();
});
document.getElementById("loginTheme").addEventListener("click", () => {
    localStorage.setItem("shopship-theme", document.body.classList.contains("dark-mode") ? "light" : "dark");
    location.reload();
});

ShopShipReady.then(user => {
    if (!user) {
        document.getElementById("loginLanguage").textContent =
            localStorage.getItem("shopship-language") === "BS" ? "BS | EN" : "EN | BS";
        document.getElementById("loginTheme").textContent =
            document.body.classList.contains("dark-mode") ? "☀" : "☾";
        document.body.classList.toggle("dark-mode", localStorage.getItem("shopship-theme") === "dark");
    }
});
