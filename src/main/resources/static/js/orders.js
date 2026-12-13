const ordersApi = "/api/orders";
const shipmentsApi = "/api/shipments";
const returnsApi = "/api/returns";
const tableBody = document.getElementById("ordersTableBody");
const searchInput = document.getElementById("orderSearch");
const statusFilter = document.getElementById("statusFilter");
const noOrders = document.getElementById("noOrders");
const ordersCount = document.getElementById("ordersCount");
const showingOrders = document.getElementById("showingOrders");
const totalOrdersFooter = document.getElementById("totalOrdersFooter");
const ordersMessage = document.getElementById("ordersMessage");

let orders = [];
let shipmentByOrderId = new Map();
let returnByOrderId = new Map();

async function requestJson(url) {
    return ShopShip.api(url);
}

function shipmentStatus(order) {
    const shipment = shipmentByOrderId.get(order.id);
    const status = (shipment?.status || order.status || "CREATED").toLowerCase().replaceAll(" ", "_");

    if (status === "delivered") {
        return {key: "delivered", label: ShopShip.t("Delivered")};
    }
    if (["label_created", "pre_transit", "in_transit", "out_for_delivery", "available_for_pickup"].includes(status)) {
        return {
            key: "transit",
            label: ShopShip.t(["label_created", "pre_transit"].includes(status) ? "Label created" : "In Transit")
        };
    }
    if (["created", "pending", "rates_available"].includes(status)) {
        return {key: "pending", label: ShopShip.t("Pending")};
    }
    return {key: "other", label: ShopShip.t(status.toUpperCase()) || status.replaceAll("_", " ")};
}

function formatDate(value) {
    if (!value) {
        return "—";
    }
    const date = new Date(value);
    return Number.isNaN(date.getTime())
        ? "—"
        : new Intl.DateTimeFormat(ShopShip.language === "BS" ? "bs-BA" : "en-US", {dateStyle: "medium"}).format(date);
}

function initials(name) {
    return (name || "Customer")
        .split(/\s+/)
        .filter(Boolean)
        .slice(0, 2)
        .map(part => part[0].toUpperCase())
        .join("");
}

function makeCell(value, className) {
    const cell = document.createElement("td");
    cell.textContent = value;
    if (className) {
        cell.className = className;
    }
    return cell;
}

function renderOrderDetails(order) {
    const detailRow = document.createElement("tr");
    detailRow.className = "order-detail-row";
    const cell = document.createElement("td");
    cell.colSpan = 8;

    const content = document.createElement("div");
    content.className = "order-detail-content";

    const address = document.createElement("p");
    address.textContent = `${ShopShip.t("Ship to")}: ${order.shippingName}, ${order.shippingStreet}, ${order.shippingCity}, ${order.shippingPostalCode}, ${order.shippingCountry}`;
    content.appendChild(address);

    const itemList = document.createElement("ul");
    (order.items || []).forEach(item => {
        const itemRow = document.createElement("li");
        itemRow.textContent = `${item.productName} × ${item.quantity}`;
        itemList.appendChild(itemRow);
    });
    if (!order.items?.length) {
        const noItems = document.createElement("li");
        noItems.textContent = ShopShip.t("No items recorded");
        itemList.appendChild(noItems);
    }
    content.appendChild(itemList);

    const total = document.createElement("p");
    total.textContent = `${ShopShip.t("Order total")}: ${order.totalAmount ?? "—"}`;
    content.appendChild(total);
    cell.appendChild(content);
    detailRow.appendChild(cell);
    return detailRow;
}

function renderReturnRequestCell(request) {
    const cell = document.createElement("td");
    cell.className = "orders-return-cell";
    if (!request) {
        const none = document.createElement("span");
        none.className = "order-no-return-request";
        none.textContent = ShopShip.t("No return request");
        cell.appendChild(none);
        return cell;
    }

    const badge = document.createElement("span");
    badge.className = "order-return-request-badge";
    badge.textContent = ShopShip.t("YES — Return request submitted");
    cell.appendChild(badge);

    if (request.reason) {
        const reason = document.createElement("small");
        reason.textContent = `${ShopShip.t("Reason")}: ${request.reason}`;
        cell.appendChild(reason);
    }
    const status = document.createElement("small");
    status.className = "order-return-request-status";
    status.textContent = ShopShip.t(String(request.status || "REQUESTED").toUpperCase());
    cell.appendChild(status);
    return cell;
}

function appendActionButtons(row, order, state) {
    const action = document.createElement("td");
    const actionGroup = document.createElement("div");
    actionGroup.className = "order-action-group";
    const viewButton = document.createElement("button");
    viewButton.className = "order-action-btn view-btn";
    viewButton.type = "button";
    viewButton.textContent = ShopShip.t("View");
    viewButton.setAttribute("aria-expanded", "false");
    viewButton.addEventListener("click", () => {
        const existingDetails = row.nextElementSibling;
        if (existingDetails?.classList.contains("order-detail-row")) {
            existingDetails.remove();
            viewButton.setAttribute("aria-expanded", "false");
            return;
        }
        row.after(renderOrderDetails(order));
        viewButton.setAttribute("aria-expanded", "true");
    });
    actionGroup.appendChild(viewButton);

    if (state.key === "pending") {
        const shipButton = document.createElement("button");
        shipButton.className = "order-action-btn ship-btn";
        shipButton.type = "button";
        shipButton.textContent = ShopShip.t("Ship Order →");
        shipButton.addEventListener("click", () => {
            const query = new URLSearchParams({orderId: String(order.id)});
            window.location.assign(`shipments.html?${query.toString()}#createShipmentForm`);
        });
        actionGroup.appendChild(shipButton);
    } else if (state.key === "transit" || state.key === "delivered") {
        const shipment = shipmentByOrderId.get(order.id);
        if (shipment?.trackingCode) {
            const trackingLink = document.createElement("a");
            trackingLink.className = "order-action-btn view-btn";
            trackingLink.href = shipment.trackingUrl || `shipments.html`;
            trackingLink.target = shipment.trackingUrl ? "_blank" : "_self";
            trackingLink.rel = "noopener";
            trackingLink.textContent = ShopShip.t("Track");
            actionGroup.appendChild(trackingLink);
        }
    }
    action.appendChild(actionGroup);
    row.appendChild(action);
}

function renderOrder(order) {
    const state = shipmentStatus(order);
    const row = document.createElement("tr");
    row.dataset.status = state.key;

    row.appendChild(makeCell(`#${order.id}`, "order-id"));

    const customerCell = document.createElement("td");
    const customer = document.createElement("div");
    customer.className = "customer-info";
    const avatar = document.createElement("div");
    avatar.className = "customer-avatar avatar-blue";
    avatar.textContent = initials(order.customerName);
    const customerName = document.createElement("span");
    customerName.textContent = order.customerName || `Customer #${order.customerId}`;
    customer.append(avatar, customerName);
    customerCell.appendChild(customer);
    row.appendChild(customerCell);

    row.appendChild(makeCell(formatDate(order.createdAt)));
    row.appendChild(makeCell(`${order.shippingCity || "—"}, ${order.shippingCountry || "—"}`));
    const itemCount = (order.items || []).reduce((total, item) => total + Number(item.quantity || 0), 0);
    row.appendChild(makeCell(`${itemCount} ${ShopShip.t(itemCount === 1 ? "item" : "items")}`));

    const statusCell = document.createElement("td");
    const status = document.createElement("span");
    status.className = `status ${state.key}${state.label === ShopShip.t("Label created") ? " label-created" : ""}`;
    status.textContent = state.label;
    statusCell.appendChild(status);
    row.appendChild(statusCell);

    row.appendChild(renderReturnRequestCell(returnByOrderId.get(Number(order.id))));
    appendActionButtons(row, order, state);
    return row;
}

function updateStats() {
    const states = orders.map(shipmentStatus);
    document.getElementById("totalOrdersStat").textContent = String(orders.length);
    document.getElementById("pendingOrdersStat").textContent =
        String(states.filter(state => state.key === "pending").length);
    document.getElementById("shippedOrdersStat").textContent =
        String(states.filter(state => state.key === "transit").length);
    document.getElementById("deliveredOrdersStat").textContent =
        String(states.filter(state => state.key === "delivered").length);
}

function filterOrders() {
    const searchValue = searchInput.value.trim().toLowerCase();
    const selectedStatus = statusFilter.value;
    const visibleOrders = orders.filter(order => {
        const state = shipmentStatus(order);
        const searchable = [
            order.id,
            order.customerName,
            order.customerId,
            order.shippingCity,
            order.shippingCountry
        ].join(" ").toLowerCase();
        return searchable.includes(searchValue)
            && (selectedStatus === "all" || state.key === selectedStatus);
    });

    tableBody.replaceChildren();
    if (!visibleOrders.length) {
        noOrders.style.display = "block";
    } else {
        noOrders.style.display = "none";
        visibleOrders.forEach(order => tableBody.appendChild(renderOrder(order)));
    }
    ordersCount.textContent = `${visibleOrders.length} ${ShopShip.t(visibleOrders.length === 1 ? "order" : "orders")}`;
    showingOrders.textContent = String(visibleOrders.length);
    totalOrdersFooter.textContent = String(orders.length);
}

async function loadOrders() {
    ordersMessage.hidden = true;
    tableBody.replaceChildren();
    const loadingRow = document.createElement("tr");
    loadingRow.appendChild(makeCell("Loading orders…"));
    loadingRow.firstElementChild.colSpan = 8;
    tableBody.appendChild(loadingRow);

    try {
        const ordersPromise = requestJson(ordersApi);
        const shipmentsPromise = requestJson(shipmentsApi).catch(error => {
            ordersMessage.textContent = `${ShopShip.t("Shipment statuses could not be loaded")}: ${error.message}`;
            ordersMessage.hidden = false;
            return [];
        });
        const returnsPromise = requestJson(returnsApi).catch(error => {
            ordersMessage.textContent = `${ShopShip.t("Return requests could not be loaded")}: ${error.message}`;
            ordersMessage.hidden = false;
            return [];
        });
        const [loadedOrders, loadedShipments, loadedReturns] = await Promise.all([ordersPromise, shipmentsPromise, returnsPromise]);
        if (!Array.isArray(loadedOrders) || !Array.isArray(loadedShipments) || !Array.isArray(loadedReturns)) {
            throw new Error("The server returned an invalid order, shipment or return-request list.");
        }
        orders = loadedOrders;
        shipmentByOrderId = new Map();
        [...loadedShipments]
            .sort((left, right) => Number(left.id) - Number(right.id))
            .forEach(shipment => shipmentByOrderId.set(Number(shipment.orderId), shipment));
        returnByOrderId = new Map();
        [...loadedReturns]
            .sort((left, right) => new Date(right.requestedAt || 0) - new Date(left.requestedAt || 0))
            .forEach(item => {
                const orderId = Number(item.orderId);
                if (!returnByOrderId.has(orderId)) returnByOrderId.set(orderId, item);
            });
        updateStats();
        filterOrders();
        const requestedOrderId = new URLSearchParams(location.search).get("orderId");
        if (requestedOrderId) {
            searchInput.value = requestedOrderId;
            filterOrders();
            const target = [...tableBody.querySelectorAll("tr")].find(row => row.firstElementChild?.textContent === `#${requestedOrderId}`);
            if (target) {
                target.scrollIntoView({behavior: "smooth", block: "center"});
                target.querySelector(".view-btn")?.click();
            }
        }
    } catch (error) {
        tableBody.replaceChildren();
        const errorRow = document.createElement("tr");
        const errorCell = makeCell(`${ShopShip.t("Orders could not be loaded")}: ${error.message}`);
        errorCell.colSpan = 8;
        errorRow.appendChild(errorCell);
        tableBody.appendChild(errorRow);
        ordersMessage.textContent = `${ShopShip.t("Unable to load orders")}: ${error.message}`;
        ordersMessage.hidden = false;
        noOrders.style.display = "none";
        ordersCount.textContent = ShopShip.t("Orders unavailable");
        showingOrders.textContent = "0";
    }
}

searchInput.addEventListener("input", filterOrders);
statusFilter.addEventListener("change", filterOrders);
ShopShipReady.then(user => {
    if (user?.role === "ADMIN") loadOrders();
});
