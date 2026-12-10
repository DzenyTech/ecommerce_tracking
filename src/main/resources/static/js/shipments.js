const shipmentsApi = "/api/shipments";
const ordersApi = "/api/orders";
const tableBody = document.getElementById("shipmentsTableBody");
const createShipmentForm = document.getElementById("createShipmentForm");
const orderIdInput = document.getElementById("orderIdInput");
const orderSuggestions = document.getElementById("orderSuggestions");
const shipmentMessage = document.getElementById("shipmentMessage");
const ratesSection = document.getElementById("ratesSection");
const ratesBox = document.getElementById("shipmentRates");
const rateCount = document.getElementById("rateCount");
const shipmentResult = document.getElementById("shipmentResult");
const orderSummaryEmpty = document.getElementById("orderSummaryEmpty");
const orderSummaryContent = document.getElementById("orderSummaryContent");
const getRatesButton = document.getElementById("getRatesButton");
const ratesButtonText = document.getElementById("ratesButtonText");
const ratesSpinner = document.getElementById("ratesSpinner");

let orders = [];
let shipments = [];
let selectedOrder = null;
let selectedShipment = null;
let orderLookupTimer;
let orderLookupVersion = 0;

function showMessage(text, kind = "info") {
    shipmentMessage.textContent = text;
    shipmentMessage.dataset.kind = kind;
    shipmentMessage.hidden = !text;
}

function describeError(body, status) {
    let details = body?.details;
    if (typeof details === "string") {
        try {
            details = JSON.parse(details);
        } catch {
            details = details.trim();
        }
    }

    const apiError = details?.error;
    if (apiError?.errors?.length) {
        return apiError.errors.map(error => `${error.field || "Request"}: ${error.message}`).join("; ");
    }
    if (apiError?.message) {
        return apiError.message;
    }
    if (typeof details === "string" && details) {
        return details;
    }
    return body?.error || `Request failed (${status})`;
}

async function requestJson(url, options) {
    const response = await fetch(url, {...options, credentials: "same-origin"});
    const responseText = await response.text();
    let body = null;

    if (responseText) {
        try {
            body = JSON.parse(responseText);
        } catch {
            if (response.ok) {
                throw new Error("The server returned an invalid response.");
            }
            body = {details: responseText};
        }
    }

    if (!response.ok) {
        throw new Error(describeError(body, response.status));
    }
    if (body === null) {
        throw new Error("The server returned an empty response.");
    }
    return body;
}

function normalizedStatus(status) {
    return String(status || "created").trim().toLowerCase().replaceAll(" ", "_");
}

function statusLabel(status) {
    const labels = {
        available_for_pickup: "Available for pickup",
        cancelled: "Cancelled",
        created: "Created",
        delivered: "Delivered",
        error: "Exception",
        failure: "Exception",
        in_transit: "In transit",
        label_created: "Label created",
        out_for_delivery: "Out for delivery",
        pre_transit: "Pre-transit",
        rates_available: "Rates available",
        return_to_sender: "Returning to sender"
    };
    const key = normalizedStatus(status);
    return labels[key] || key.replaceAll("_", " ").replace(/\b\w/g, letter => letter.toUpperCase());
}

function formatDate(value, options = {dateStyle: "medium", timeStyle: "short"}) {
    if (!value) {
        return "—";
    }
    const date = new Date(value);
    return Number.isNaN(date.getTime())
        ? "—"
        : new Intl.DateTimeFormat(undefined, options).format(date);
}

function formatMoney(value, currency = "USD") {
    if (value === null || value === undefined || value === "") {
        return "—";
    }
    const amount = Number(value);
    if (!Number.isFinite(amount)) {
        return `${value ?? "—"} ${currency}`;
    }
    if (currency === "BAM") {
        const locale = ShopShip.language === "BS" ? "bs-BA" : "en-US";
        return `${new Intl.NumberFormat(locale, {
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
        }).format(amount)} KM`;
    }
    try {
        return new Intl.NumberFormat(undefined, {
            style: "currency",
            currency: currency || "USD"
        }).format(amount);
    } catch {
        return `$${amount.toFixed(2)}`;
    }
}

function createStatusBadge(status) {
    const badge = document.createElement("span");
    badge.className = "status-badge";
    badge.dataset.status = normalizedStatus(status);
    badge.textContent = statusLabel(status);
    return badge;
}

function latestEvent(events) {
    if (!Array.isArray(events) || !events.length) {
        return null;
    }
    return events.reduce((latest, event) => {
        if (!latest || new Date(event.eventDate) > new Date(latest.eventDate)) {
            return event;
        }
        return latest;
    }, null);
}

function getProgressIndex(status) {
    const progress = {
        label_created: 0,
        pre_transit: 0,
        in_transit: 1,
        out_for_delivery: 2,
        delivered: 3
    };
    return progress[normalizedStatus(status)] ?? -1;
}

function updateProgress(status) {
    const currentIndex = getProgressIndex(status);
    const steps = [...document.querySelectorAll("[data-progress-step]")];
    steps.forEach((step, index) => {
        step.classList.toggle("is-complete", currentIndex >= 0 && index < currentIndex);
        step.classList.toggle("is-active", currentIndex === index);
    });
    const percentage = currentIndex < 0 ? 0 : (currentIndex / (steps.length - 1)) * 100;
    document.getElementById("progressFill").style.width = `${percentage}%`;
}

function renderOrderSummary(order, shipment, events) {
    document.getElementById("orderSummaryTitle").textContent = "Order overview";
    orderSummaryEmpty.hidden = true;
    orderSummaryContent.hidden = false;

    document.getElementById("summaryCustomerName").textContent =
        order.customerName || order.shippingName || `Customer #${order.customerId}`;
    document.getElementById("summaryOrderMeta").textContent =
        `Order #${order.id} · ${formatDate(order.createdAt, {dateStyle: "medium"})} · ${order.status || "Created"}`;
    document.getElementById("summaryAddressName").textContent = order.shippingName || order.customerName || "Recipient";
    document.getElementById("summaryAddress").textContent = [
        order.shippingStreet,
        [order.shippingCity, order.shippingState].filter(Boolean).join(", "),
        [order.shippingPostalCode, order.shippingCountry].filter(Boolean).join(" ")
    ].filter(Boolean).join("\n");

    const items = Array.isArray(order.items) ? order.items : [];
    const unitCount = items.reduce((total, item) => total + Number(item.quantity || 0), 0);
    document.getElementById("summaryItemCount").textContent =
        `${items.length} ${items.length === 1 ? "product" : "products"} · ${unitCount} ${unitCount === 1 ? "unit" : "units"}`;
    const itemList = document.getElementById("summaryItems");
    itemList.replaceChildren();
    if (!items.length) {
        const emptyItem = document.createElement("li");
        emptyItem.textContent = "No items recorded";
        itemList.appendChild(emptyItem);
    } else {
        items.forEach(item => {
            const row = document.createElement("li");
            const name = document.createElement("span");
            name.textContent = `${item.productName || "Product"} × ${item.quantity}`;
            const subtotal = document.createElement("span");
            subtotal.textContent = formatMoney(item.subtotal ?? item.unitPrice * item.quantity);
            row.append(name, subtotal);
            itemList.appendChild(row);
        });
    }
    document.getElementById("summaryTotal").textContent = `Total · ${formatMoney(order.totalAmount)}`;

    const event = latestEvent(events);
    const status = event?.status || shipment?.status || "created";
    const badge = document.getElementById("summaryStatusBadge");
    badge.dataset.status = normalizedStatus(status);
    badge.textContent = shipment ? statusLabel(status) : "Awaiting shipment";
    document.getElementById("summaryTrackingStatus").textContent =
        shipment ? statusLabel(status) : "Not shipped";

    const trackingCode = document.getElementById("summaryTrackingCode");
    trackingCode.textContent = shipment?.trackingCode
        ? `Tracking #${shipment.trackingCode}`
        : shipment
            ? "Label not purchased yet"
            : "Create a shipment to receive tracking.";

    const lastUpdated = document.getElementById("summaryLastUpdated");
    if (event?.eventDate) {
        lastUpdated.textContent = `Last update · ${formatDate(event.eventDate)}`;
    } else if (shipment?.createdAt) {
        lastUpdated.textContent = `Shipment created · ${formatDate(shipment.createdAt)}`;
    } else {
        lastUpdated.textContent = shipment ? "No tracking activity yet" : "No shipment activity yet";
    }

    const trackingLink = document.getElementById("summaryTrackingLink");
    trackingLink.hidden = !shipment?.trackingUrl;
    if (shipment?.trackingUrl) {
        trackingLink.href = shipment.trackingUrl;
    }
    document.getElementById("summaryNoTracking").hidden = Boolean(shipment?.trackingUrl);
    document.getElementById("refreshStatusButton").hidden = !shipment?.trackingCode;
    updateProgress(shipment ? status : "created");
}

function resetOrderSummary() {
    selectedOrder = null;
    selectedShipment = null;
    orderSummaryContent.hidden = true;
    orderSummaryEmpty.hidden = false;
    document.getElementById("orderSummaryTitle").textContent = "Choose an order to get started";
}

function clearRateResults() {
    ratesSection.hidden = true;
    ratesBox.replaceChildren();
    rateCount.textContent = "";
    shipmentResult.hidden = true;
    shipmentResult.replaceChildren();
}

function populateOrderSuggestions() {
    orderSuggestions.replaceChildren();
    orders.forEach(order => {
        const option = document.createElement("option");
        option.value = String(order.id);
        option.label = `${order.customerName || order.shippingName} · ${order.shippingCity || ""}`;
        orderSuggestions.appendChild(option);
    });
}

async function loadOrderDetails(orderId, preferredShipmentId = null, scrollToSummary = false) {
    const id = Number(orderId);
    if (!Number.isInteger(id) || id < 1) {
        resetOrderSummary();
        return;
    }

    const version = ++orderLookupVersion;
    document.getElementById("orderSummaryTitle").textContent = `Loading order #${id}…`;
    orderSummaryContent.hidden = true;
    orderSummaryEmpty.hidden = false;

    try {
        const [order, orderShipments] = await Promise.all([
            requestJson(`${ordersApi}/${id}`),
            requestJson(`${shipmentsApi}/by-order/${id}`)
        ]);
        if (version !== orderLookupVersion) {
            return;
        }

        const candidates = [...orderShipments].sort((left, right) => Number(right.id) - Number(left.id));
        const shipment = preferredShipmentId
            ? candidates.find(item => Number(item.id) === Number(preferredShipmentId)) || candidates[0] || null
            : candidates[0] || null;
        let events = [];
        if (shipment) {
            try {
                events = await requestJson(`${shipmentsApi}/${shipment.id}/events`);
            } catch (error) {
                showMessage(`Tracking history could not be loaded: ${error.message}`, "error");
            }
        }
        if (version !== orderLookupVersion) {
            return;
        }

        selectedOrder = order;
        selectedShipment = shipment;
        renderOrderSummary(order, shipment, events);
        if (scrollToSummary) {
            document.getElementById("orderSummary").scrollIntoView({behavior: "smooth", block: "start"});
        }
    } catch (error) {
        if (version !== orderLookupVersion) {
            return;
        }
        resetOrderSummary();
        document.getElementById("orderSummaryTitle").textContent = `Order #${id} could not be loaded`;
        showMessage(error.message, "error");
    }
}

function scheduleOrderLookup(immediate = false) {
    clearTimeout(orderLookupTimer);
    clearRateResults();
    showMessage("");
    const value = orderIdInput.value.trim();
    if (!value) {
        orderLookupVersion++;
        resetOrderSummary();
        return;
    }
    if (!/^[1-9]\d*$/.test(value)) {
        orderLookupVersion++;
        resetOrderSummary();
        return;
    }
    if (immediate) {
        loadOrderDetails(value);
    } else {
        orderLookupTimer = setTimeout(() => loadOrderDetails(value), 350);
    }
}

function formatCarrierMark(carrier) {
    return String(carrier || "SHIP")
        .replace(/[^a-z0-9]/gi, "")
        .slice(0, 4)
        .toUpperCase() || "SHIP";
}

function renderRates(result, orderId) {
    ratesBox.replaceChildren();
    const rates = Array.isArray(result.rates) ? result.rates : [];
    rateCount.textContent = `${rates.length} ${rates.length === 1 ? "option" : "options"}`;
    ratesSection.hidden = false;

    if (!rates.length) {
        const empty = document.createElement("p");
        empty.className = "form-message";
        empty.textContent = "EasyPost returned no rates for this package and address.";
        ratesBox.appendChild(empty);
        return;
    }

    rates.forEach(rate => {
        const card = document.createElement("article");
        card.className = "rate-card";

        const carrierRow = document.createElement("div");
        carrierRow.className = "rate-carrier-row";
        const mark = document.createElement("span");
        mark.className = "carrier-mark";
        mark.textContent = formatCarrierMark(rate.carrier);
        const carrier = document.createElement("h3");
        carrier.className = "rate-carrier-name";
        carrier.textContent = rate.carrier || "Carrier";
        carrierRow.append(mark, carrier);

        const service = document.createElement("p");
        service.className = "rate-service";
        service.textContent = rate.local
            ? `${rate.service || "Local service"} · Bosnia and Herzegovina`
            : rate.service || "Standard service";

        const priceRow = document.createElement("div");
        priceRow.className = "rate-price-row";
        const price = document.createElement("strong");
        price.className = "rate-price";
        price.textContent = formatMoney(rate.rate, rate.currency || "USD");
        const delivery = document.createElement("span");
        delivery.className = "rate-delivery";
        delivery.textContent = rate.deliveryDays
            ? `${rate.deliveryDays} ${Number(rate.deliveryDays) === 1 ? "day" : "days"}`
            : "Delivery estimate unavailable";
        priceRow.append(price, delivery);

        const buyButton = document.createElement("button");
        buyButton.type = "button";
        buyButton.className = "rate-buy-button";
        buyButton.textContent = "Buy label";
        buyButton.addEventListener("click", () => buyLabel(result.shipment.id, rate, orderId, buyButton));

        card.append(carrierRow, service, priceRow, buyButton);
        ratesBox.appendChild(card);
    });
}

async function buyLabel(shipmentId, rate, orderId, button) {
    button.disabled = true;
    button.textContent = "Buying label…";
    let purchaseCompleted = false;
    try {
        const purchased = await requestJson(`${shipmentsApi}/${shipmentId}/buy`, {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify({rateId: rate.id})
        });
        purchaseCompleted = true;
        showMessage("Label purchased. Tracking details have been saved.");
        renderPurchaseResult(purchased);
        ratesBox.querySelectorAll(".rate-buy-button").forEach(candidate => {
            candidate.disabled = true;
            if (candidate !== button) {
                candidate.textContent = "Label purchased";
            }
        });
        try {
            await loadShipments();
        } catch (error) {
            showMessage(`Label purchased, but the shipment list could not refresh: ${error.message}`, "error");
        }
        orderIdInput.value = String(orderId);
        await loadOrderDetails(orderId, shipmentId);
    } catch (error) {
        if (purchaseCompleted) {
            showMessage(`Label purchased, but the page could not refresh: ${error.message}`, "error");
        } else {
            showMessage(error.message, "error");
            button.disabled = false;
            button.textContent = "Buy label";
        }
    }
}

function renderPurchaseResult(shipment) {
    shipmentResult.replaceChildren();
    shipmentResult.hidden = false;

    const copy = document.createElement("div");
    copy.className = "purchase-copy";
    const heading = document.createElement("h3");
    heading.textContent = "Shipping label purchased";
    const details = document.createElement("p");
    details.textContent = shipment.trackingCode
        ? `Tracking number: ${shipment.trackingCode}`
        : "The label was purchased, but no tracking number was returned.";
    copy.append(heading, details);

    const actions = document.createElement("div");
    actions.className = "purchase-actions";
    if (shipment.trackingCode) {
        const copyButton = document.createElement("button");
        copyButton.type = "button";
        copyButton.className = "copy-tracking-button";
        copyButton.textContent = "Copy tracking";
        copyButton.addEventListener("click", async () => {
            try {
                await navigator.clipboard.writeText(shipment.trackingCode);
                showMessage("Tracking number copied.");
            } catch {
                showMessage("Could not copy automatically. Select and copy the tracking number from the order card.", "error");
            }
        });
        actions.appendChild(copyButton);
    }
    if (shipment.labelUrl) {
        const labelLink = document.createElement("a");
        labelLink.className = "label-link";
        labelLink.href = shipment.labelUrl;
        labelLink.target = "_blank";
        labelLink.rel = "noopener";
        labelLink.textContent = "Open / download label";
        actions.appendChild(labelLink);
    }
    if (shipment.trackingUrl) {
        const trackingLink = document.createElement("a");
        trackingLink.className = "label-link";
        trackingLink.href = shipment.trackingUrl;
        trackingLink.target = "_blank";
        trackingLink.rel = "noopener";
        trackingLink.textContent = "Track package";
        actions.appendChild(trackingLink);
    }

    shipmentResult.append(copy, actions);
}

function tableCell(text, className) {
    const cell = document.createElement("td");
    cell.textContent = text;
    if (className) {
        cell.className = className;
    }
    return cell;
}

function createTableAction(label, action, disabled = false) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "table-action";
    button.textContent = label;
    button.disabled = disabled;
    button.addEventListener("click", action);
    return button;
}

function renderShipments() {
    tableBody.replaceChildren();
    document.getElementById("shipmentCount").textContent =
        `${shipments.length} ${shipments.length === 1 ? "shipment" : "shipments"}`;

    if (!shipments.length) {
        const row = document.createElement("tr");
        const cell = tableCell("No shipments yet. Select an order above to get started.", "table-message");
        cell.colSpan = 7;
        row.appendChild(cell);
        tableBody.appendChild(row);
        return;
    }

    [...shipments]
        .sort((left, right) => Number(right.id) - Number(left.id))
        .forEach(shipment => {
            const row = document.createElement("tr");
            row.appendChild(tableCell(`SHP-${shipment.id}`, "shipment-id"));
            row.appendChild(tableCell(`#${shipment.orderId}`));
            row.appendChild(tableCell(shipment.trackingCode || "Not purchased", "table-tracking"));

            const carrierCell = document.createElement("td");
            const carrierName = document.createElement("strong");
            carrierName.textContent = shipment.carrier || "—";
            const serviceName = document.createElement("div");
            serviceName.textContent = shipment.service || "";
            carrierCell.append(carrierName, serviceName);
            row.appendChild(carrierCell);

            row.appendChild(tableCell(shipment.destinationCity || "—"));
            const statusCell = document.createElement("td");
            statusCell.appendChild(createStatusBadge(shipment.status));
            row.appendChild(statusCell);

            const actionCell = document.createElement("td");
            const actions = document.createElement("div");
            actions.className = "table-actions";
            if (shipment.trackingUrl) {
                const trackingLink = document.createElement("a");
                trackingLink.className = "table-action";
                trackingLink.href = shipment.trackingUrl;
                trackingLink.target = "_blank";
                trackingLink.rel = "noopener";
                trackingLink.textContent = "Track";
                actions.appendChild(trackingLink);
            } else {
                actions.appendChild(createTableAction(
                    "Track",
                    () => refreshShipment(shipment),
                    !shipment.trackingCode
                ));
            }
            if (shipment.labelUrl) {
                const labelLink = document.createElement("a");
                labelLink.className = "table-action";
                labelLink.href = shipment.labelUrl;
                labelLink.target = "_blank";
                labelLink.rel = "noopener";
                labelLink.textContent = "Label";
                actions.appendChild(labelLink);
            } else {
                actions.appendChild(createTableAction("Label", () => {}, true));
            }
            actions.appendChild(createTableAction(
                "Details",
                () => {
                    orderIdInput.value = String(shipment.orderId);
                    clearRateResults();
                    showMessage("");
                    loadOrderDetails(shipment.orderId, shipment.id, true);
                }
            ));
            actionCell.appendChild(actions);
            row.appendChild(actionCell);
            tableBody.appendChild(row);
        });
}

async function loadShipments() {
    shipments = await requestJson(shipmentsApi);
    if (!Array.isArray(shipments)) {
        throw new Error("The server returned an invalid shipment list.");
    }
    renderShipments();
}

async function refreshShipment(shipment) {
    if (!shipment.trackingCode) {
        return;
    }
    try {
        await requestJson(`${shipmentsApi}/${shipment.id}/refresh`, {method: "POST"});
        await loadShipments();
        orderIdInput.value = String(shipment.orderId);
        await loadOrderDetails(shipment.orderId, shipment.id);
        showMessage("Tracking status refreshed.");
    } catch (error) {
        showMessage(error.message, "error");
    }
}

function setRatesLoading(loading) {
    getRatesButton.disabled = loading;
    ratesSpinner.hidden = !loading;
    ratesButtonText.textContent = loading ? "Getting rates…" : "Get EasyPost rates";
}

createShipmentForm.addEventListener("submit", async event => {
    event.preventDefault();
    const orderId = Number(orderIdInput.value);
    if (!Number.isInteger(orderId) || orderId < 1) {
        showMessage("Enter a valid order ID.", "error");
        return;
    }

    if (!selectedOrder || Number(selectedOrder.id) !== orderId) {
        await loadOrderDetails(orderId);
    }
    if (!selectedOrder || Number(selectedOrder.id) !== orderId) {
        return;
    }

    clearRateResults();
    showMessage("Requesting EasyPost rates…");
    setRatesLoading(true);
    const data = Object.fromEntries(new FormData(createShipmentForm));
    ["orderId", "weightOunces", "lengthInches", "widthInches", "heightInches"]
        .forEach(key => data[key] = Number(data[key]));

    try {
        const result = await requestJson(shipmentsApi, {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify(data)
        });
        renderRates(result, orderId);
        showMessage("Choose a carrier rate to purchase the shipping label.");
        try {
            await loadShipments();
        } catch (error) {
            showMessage(`Rates are ready, but the shipment list could not refresh: ${error.message}`, "error");
        }
        await loadOrderDetails(orderId, result.shipment.id);
    } catch (error) {
        showMessage(error.message, "error");
    } finally {
        setRatesLoading(false);
    }
});

orderIdInput.addEventListener("input", () => scheduleOrderLookup());
orderIdInput.addEventListener("change", () => scheduleOrderLookup(true));

document.getElementById("refreshStatusButton").addEventListener("click", async event => {
    if (!selectedShipment) {
        return;
    }
    const button = event.currentTarget;
    button.disabled = true;
    button.textContent = "Refreshing…";
    try {
        await requestJson(`${shipmentsApi}/${selectedShipment.id}/refresh`, {method: "POST"});
        await loadShipments();
        await loadOrderDetails(selectedOrder.id, selectedShipment.id);
        showMessage("Tracking status refreshed.");
    } catch (error) {
        showMessage(error.message, "error");
    } finally {
        button.disabled = false;
        button.textContent = "Refresh status";
    }
});

document.getElementById("trackPackageForm").addEventListener("submit", async event => {
    event.preventDefault();
    const code = document.getElementById("trackingCodeInput").value.trim();
    if (!code) {
        showMessage("Enter a tracking number first.", "error");
        return;
    }

    const button = document.getElementById("trackPackageButton");
    button.disabled = true;
    try {
        const shipment = await requestJson(`${shipmentsApi}/tracking/${encodeURIComponent(code)}`);
        await requestJson(`${shipmentsApi}/${shipment.id}/refresh`, {method: "POST"});
        await loadShipments();
        orderIdInput.value = String(shipment.orderId);
        await loadOrderDetails(shipment.orderId, shipment.id, true);
        showMessage("Tracking information refreshed.");
    } catch (error) {
        showMessage(error.message, "error");
    } finally {
        button.disabled = false;
    }
});

async function initialize() {
    try {
        const [loadedOrders, loadedShipments] = await Promise.all([
            requestJson(ordersApi),
            requestJson(shipmentsApi)
        ]);
        if (!Array.isArray(loadedOrders) || !Array.isArray(loadedShipments)) {
            throw new Error("The server returned invalid order or shipment data.");
        }
        orders = loadedOrders;
        shipments = loadedShipments;
        populateOrderSuggestions();
        renderShipments();

        const requestedOrderId = new URLSearchParams(window.location.search).get("orderId");
        if (requestedOrderId && /^[1-9]\d*$/.test(requestedOrderId)) {
            orderIdInput.value = requestedOrderId;
            await loadOrderDetails(requestedOrderId);
        }
    } catch (error) {
        const row = document.createElement("tr");
        const cell = tableCell(`Could not load shipments: ${error.message}`, "table-message");
        cell.colSpan = 7;
        row.appendChild(cell);
        tableBody.replaceChildren(row);
        document.getElementById("shipmentCount").textContent = "Unavailable";
        showMessage(error.message, "error");
    }
}

ShopShipReady.then(user => {
    if (user?.role === "ADMIN") initialize();
});
