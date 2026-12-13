function dashboardStatus(order, shipment) {
    const raw = String(shipment?.status || order.status || "PENDING").toUpperCase();
    if (raw === "DELIVERED") return {label: "Delivered", className: "delivered"};
    if (["IN_TRANSIT", "OUT_FOR_DELIVERY"].includes(raw)) {
        return {label: "In Transit", className: "transit"};
    }
    if (raw === "PRE_TRANSIT" || raw === "LABEL_CREATED") {
        return {label: "Label created", className: "label-created"};
    }
    if (raw === "RETURN_REQUESTED") return {label: "Return requested", className: "return-requested"};
    return {label: "Pending", className: "pending"};
}

function dashboardDate(value) {
    if (!value) return "—";
    const date = new Date(value);
    return Number.isNaN(date.getTime())
        ? "—"
        : new Intl.DateTimeFormat(ShopShip.language === "BS" ? "bs-BA" : "en-US", {dateStyle: "medium"}).format(date);
}

function relativeActivityTime(value) {
    if (!value) return "—";
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return "—";
    const seconds = Math.round((date.getTime() - Date.now()) / 1000);
    const units = [
        ["year", 31536000],
        ["month", 2592000],
        ["week", 604800],
        ["day", 86400],
        ["hour", 3600],
        ["minute", 60]
    ];
    const formatter = new Intl.RelativeTimeFormat(ShopShip.language === "BS" ? "bs-BA" : "en-US", {numeric: "auto"});
    for (const [unit, length] of units) {
        if (Math.abs(seconds) >= length) return formatter.format(Math.round(seconds / length), unit);
    }
    return formatter.format(seconds, "second");
}

function activityCopy(notification) {
    const isReturn = String(notification.type || "").toUpperCase().includes("RETURN");
    const orderId = notification.orderId || "";
    if (ShopShip.language === "BS" && isReturn) {
        return {
            title: ShopShip.t("Return request received"),
            message: `Zahtjev za povrat za narudžbu #${orderId} je zaprimljen.`
        };
    }
    if (ShopShip.language === "BS" && String(notification.type || "").toUpperCase() === "ORDER") {
        const customer = String(notification.message || "").match(/was placed by (.+)\.$/i)?.[1];
        return {
            title: ShopShip.t("New order received"),
            message: customer
                ? `Narudžba #${orderId} je kreirana za kupca ${customer}.`
                : `Kreirana je narudžba #${orderId}.`
        };
    }
    return {
        title: ShopShip.t(notification.title || (isReturn ? "Return request received" : "New order received")),
        message: notification.message || `Order #${orderId}`
    };
}

function renderRecentActivity(notifications) {
    const timeline = document.getElementById("recentActivity");
    timeline.replaceChildren();
    const recent = Array.isArray(notifications) ? notifications.slice(0, 3) : [];
    if (!recent.length) {
        const empty = document.createElement("p");
        empty.className = "activity-empty";
        empty.textContent = ShopShip.t("No recent activity.");
        timeline.appendChild(empty);
        return;
    }
    recent.forEach(notification => {
        const isReturn = String(notification.type || "").toUpperCase().includes("RETURN");
        const entry = document.createElement("article");
        entry.className = "activity-entry";
        const icon = document.createElement("div");
        icon.className = `timeline-icon ${isReturn ? "transit-timeline" : "pending-timeline"}`;
        icon.textContent = isReturn ? "↩" : "+";
        const details = document.createElement("div");
        details.className = "activity-details";
        const copy = activityCopy(notification);
        const title = document.createElement("h4");
        title.textContent = copy.title;
        const message = document.createElement("p");
        message.textContent = copy.message;
        const time = document.createElement("span");
        time.textContent = relativeActivityTime(notification.createdAt);
        details.append(title, message, time);
        entry.append(icon, details);
        timeline.appendChild(entry);
    });
}

function setShipmentOverview(shipments) {
    const outbound = shipments.filter(shipment => !shipment.isReturn);
    const total = outbound.length;
    const delivered = outbound.filter(shipment => String(shipment.status).toUpperCase() === "DELIVERED").length;
    const transit = outbound.filter(shipment => ["IN_TRANSIT", "OUT_FOR_DELIVERY"].includes(String(shipment.status).toUpperCase())).length;
    const pending = Math.max(total - delivered - transit, 0);

    document.getElementById("statTotalShipments").textContent = String(total);
    document.getElementById("shipmentDelivered").textContent = String(delivered);
    document.getElementById("shipmentTransit").textContent = String(transit);
    document.getElementById("shipmentPending").textContent = String(pending);

    const width = count => total ? `${(count / total) * 100}%` : "0%";
    document.getElementById("shipmentDeliveredSegment").style.width = width(delivered);
    document.getElementById("shipmentTransitSegment").style.width = width(transit);
    document.getElementById("shipmentPendingSegment").style.width = width(pending);
}

async function loadDashboard() {
    const message = document.getElementById("dashboardMessage");
    try {
        const notificationsPromise = ShopShip.api("/api/notifications")
            .then(response => ({response}))
            .catch(error => ({error}));
        const [stats, orders, shipments] = await Promise.all([
            ShopShip.api("/api/dashboard/stats"),
            ShopShip.api("/api/orders"),
            ShopShip.api("/api/shipments")
        ]);
        document.getElementById("statTotalOrders").textContent = String(stats.totalOrders ?? 0);
        document.getElementById("statTransit").textContent = String(stats.inTransit ?? 0);
        document.getElementById("statReturns").textContent = String(stats.pendingReturns ?? 0);
        setShipmentOverview(shipments);

        const latestShipmentByOrder = new Map();
        [...shipments].sort((a, b) => Number(a.id) - Number(b.id))
            .forEach(shipment => latestShipmentByOrder.set(Number(shipment.orderId), shipment));
        const body = document.getElementById("recentOrdersBody");
        body.replaceChildren();
        const recent = [...orders].sort((a, b) => Number(b.id) - Number(a.id)).slice(0, 4);
        if (!recent.length) {
            const row = document.createElement("tr");
            const cell = document.createElement("td");
            cell.colSpan = 5;
            cell.className = "table-empty";
            cell.textContent = ShopShip.t("No orders found");
            row.appendChild(cell);
            body.appendChild(row);
        } else {
            recent.forEach(order => {
                const row = document.createElement("tr");
                const status = dashboardStatus(order, latestShipmentByOrder.get(Number(order.id)));
                const values = [
                    ["#" + order.id, "order-id"],
                    [order.customerName || "—", ""],
                    [dashboardDate(order.createdAt), ""],
                    [`${order.shippingCity || "—"}, ${order.shippingCountry || "—"}`, ""]
                ];
                values.forEach(([text, className]) => {
                    const cell = document.createElement("td");
                    cell.textContent = text;
                    if (className) cell.className = className;
                    row.appendChild(cell);
                });
                const statusCell = document.createElement("td");
                const badge = document.createElement("span");
                badge.className = `status ${status.className}`;
                badge.textContent = ShopShip.t(status.label);
                statusCell.appendChild(badge);
                row.appendChild(statusCell);
                row.tabIndex = 0;
                row.setAttribute("aria-label", `${ShopShip.t("Order")} ${order.id}`);
                row.addEventListener("click", () => location.assign(`orders.html?orderId=${encodeURIComponent(order.id)}`));
                body.appendChild(row);
            });
        }

        const activityResult = await notificationsPromise;
        if (activityResult.error) {
            const activityMessage = document.getElementById("activityMessage");
            activityMessage.textContent = `${ShopShip.t("Recent activity could not be loaded")}: ${activityResult.error.message}`;
            activityMessage.hidden = false;
            renderRecentActivity([]);
        } else {
            const activityResponse = activityResult.response;
            renderRecentActivity(activityResponse?.notifications);
            document.getElementById("activityMessage").hidden = true;
        }
    } catch (error) {
        message.textContent = `${ShopShip.t("Dashboard data could not be loaded")}: ${error.message}`;
        message.hidden = false;
        const body = document.getElementById("recentOrdersBody");
        body.replaceChildren();
        const row = document.createElement("tr");
        const cell = document.createElement("td");
        cell.colSpan = 5;
        cell.className = "table-empty";
        cell.textContent = ShopShip.t("Dashboard data could not be loaded");
        row.appendChild(cell);
        body.appendChild(row);
    }
}

ShopShipReady.then(user => {
    if (user?.role === "ADMIN") loadDashboard();
});
