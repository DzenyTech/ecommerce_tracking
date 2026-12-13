const customerOrderForm = document.getElementById("customerOrderForm");
const customerOrders = document.getElementById("customerOrders");
const portalMessage = document.getElementById("portalMessage");
const productSelect = document.getElementById("productSelect");
const quantityInput = customerOrderForm.elements.namedItem("quantity");
const weightInput = document.getElementById("weightOunces");
const parcelDefaults = {weightOunces: 16, lengthInches: 10, widthInches: 8, heightInches: 4};
let products = [];
let defaultWeightPerItem = parcelDefaults.weightOunces;
let weightEditedByCustomer = false;

function portalMessageText(message, kind = "info") {
    portalMessage.textContent = ShopShip.t(message);
    portalMessage.dataset.kind = kind;
    portalMessage.hidden = !message;
}

function money(value) {
    const amount = Number(value);
    return Number.isFinite(amount) ? new Intl.NumberFormat(undefined, {style: "currency", currency: "USD"}).format(amount) : "—";
}

function dateTime(value) {
    if (!value) return "—";
    const date = new Date(value);
    return Number.isNaN(date.getTime())
        ? "—"
        : new Intl.DateTimeFormat(ShopShip.language === "BS" ? "bs-BA" : "en-US", {dateStyle: "medium", timeStyle: "short"}).format(date);
}

function statusLabel(status) {
    const normalized = String(status || "PENDING").toUpperCase().replaceAll(" ", "_");
    const knownLabels = {
        OUT_FOR_DELIVERY: "Out for delivery",
        PRE_TRANSIT: "Pre-transit",
        LABEL_CREATED: "Label created",
        RETURN_REQUESTED: "Return requested",
        RATES_AVAILABLE: "Rates available",
        CREATED: "Pending",
        PENDING: "Pending",
        IN_TRANSIT: "In Transit",
        DELIVERED: "Delivered"
    };
    return ShopShip.t(knownLabels[normalized] || normalized);
}

function deliveredEvent(events) {
    return events.find(event => String(event.status || "").toLowerCase() === "delivered") || null;
}

function remainingReturnDays(deliveredAt) {
    if (!deliveredAt) return null;
    const elapsed = Date.now() - new Date(deliveredAt).getTime();
    if (!Number.isFinite(elapsed)) return null;
    return Math.max(0, 14 - Math.floor(elapsed / 86400000));
}

function renderReturnForm(order, daysLeft, allowBeforeDelivery = false) {
    const wrapper = document.createElement("div");
    wrapper.className = "portal-return-box portal-order-return";
    if (daysLeft === null) {
        const note = document.createElement("p");
        note.textContent = allowBeforeDelivery
            ? ShopShip.t("You can request a return before delivery; the 14-day period starts after delivery.")
            : ShopShip.t("Delivery date is not available yet.");
        wrapper.appendChild(note);
    } else {
        const note = document.createElement("p");
        note.className = daysLeft > 0 ? "return-deadline-open" : "return-deadline-closed";
        note.textContent = daysLeft > 0
            ? `${ShopShip.t("Return period remaining")}: ${daysLeft} ${ShopShip.t(daysLeft === 1 ? "day" : "days")}.`
            : ShopShip.t("The 14-day return period has ended.");
        wrapper.appendChild(note);
    }

    const toggle = document.createElement("button");
    toggle.className = "portal-primary-button portal-return-trigger";
    toggle.type = "button";
    toggle.setAttribute("aria-expanded", "false");
    toggle.innerHTML = `<span>${ShopShip.t("Request return")}</span><span class="portal-return-trigger-arrow" aria-hidden="true">→</span>`;
    if ((!allowBeforeDelivery && daysLeft === null) || (daysLeft !== null && daysLeft <= 0)) {
        toggle.disabled = true;
        toggle.title = ShopShip.t("Return is unavailable");
        wrapper.appendChild(toggle);
        return wrapper;
    }

    const form = document.createElement("form");
    form.className = "customer-return-form";
    form.hidden = true;
    form.innerHTML = `
        <label>${ShopShip.t("Return reason")}
            <select name="reason" required>
                <option value="">${ShopShip.t("Choose a reason")}</option>
                <option value="Damaged item">${ShopShip.t("Damaged item")}</option>
                <option value="Wrong item received">${ShopShip.t("Wrong item received")}</option>
                <option value="No longer needed">${ShopShip.t("No longer needed")}</option>
                <option value="Other">${ShopShip.t("Other")}</option>
            </select>
        </label>
        <label>${ShopShip.t("Additional notes (optional)")}
            <textarea name="notes" rows="2" maxlength="1000" placeholder="${ShopShip.t("Tell us a little more")}"></textarea>
        </label>
        <button class="portal-primary-button portal-return-submit" type="submit">${ShopShip.t("Submit return request")} <span aria-hidden="true">→</span></button>
    `;
    toggle.addEventListener("click", () => {
        const expanded = toggle.getAttribute("aria-expanded") === "true";
        toggle.setAttribute("aria-expanded", String(!expanded));
        form.hidden = expanded;
    });
    form.addEventListener("submit", async event => {
        event.preventDefault();
        const button = form.querySelector("button");
        const values = new FormData(form);
        button.disabled = true;
        try {
            await ShopShip.api("/api/returns", {
                method: "POST",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify({
                    orderId: order.id,
                    reason: String(values.get("reason") || ""),
                    notes: String(values.get("notes") || "").trim() || null
                })
            });
            portalMessageText("Return request submitted.", "success");
            try {
                await loadCustomerOrders();
            } catch (error) {
                portalMessageText(`Return request submitted, but orders could not refresh: ${error.message}`, "error");
            }
        } catch (error) {
            portalMessageText(error.message, "error");
            button.disabled = false;
        }
    });
    wrapper.append(toggle, form);
    return wrapper;
}

function renderUnavailableReturnAction() {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "portal-primary-button portal-return-trigger";
    button.disabled = true;
    button.title = ShopShip.t("Return is available after delivery");
    button.innerHTML = `<span>${ShopShip.t("Request return")}</span><span class="portal-return-trigger-arrow" aria-hidden="true">→</span>`;
    return button;
}

function shipmentProgressIndex(status) {
    const normalized = String(status || "PENDING").toUpperCase().replaceAll(" ", "_");
    if (normalized === "DELIVERED") return 3;
    if (["IN_TRANSIT", "OUT_FOR_DELIVERY"].includes(normalized)) return 2;
    if (["PRE_TRANSIT", "LABEL_CREATED", "RATES_AVAILABLE", "PROCESSING"].includes(normalized)) return 1;
    return 0;
}

function renderOrderCard(order, shipment, events, returnRequest) {
    const card = document.createElement("article");
    card.className = "customer-order-card";
    const status = shipment?.status || order.status || "PENDING";

    const top = document.createElement("div");
    top.className = "customer-order-top";

    const titleGroup = document.createElement("div");
    titleGroup.className = "portal-order-heading";
    const icon = document.createElement("span");
    icon.className = "portal-order-icon";
    icon.setAttribute("aria-hidden", "true");
    icon.innerHTML = `<svg viewBox="0 0 24 24"><path d="M7 4.5h10a1.5 1.5 0 0 1 1.5 1.5v14H5.5V6A1.5 1.5 0 0 1 7 4.5Z"/><path d="M9 4.5V3h6v1.5M8.5 9h7M8.5 12.5h7M8.5 16h5"/></svg>`;

    const heading = document.createElement("div");
    heading.className = "portal-order-title";
    const orderId = document.createElement("span");
    orderId.className = "portal-order-id";
    orderId.textContent = `${ShopShip.t("Order")} #${order.id}`;
    const created = document.createElement("p");
    created.textContent = dateTime(order.createdAt);
    heading.append(orderId, created);

    titleGroup.append(icon, heading);
    const badge = document.createElement("span");
    badge.className = `portal-status status-${String(status).toLowerCase().replaceAll("_", "-")}`;
    const badgeIcon = document.createElement("span");
    badgeIcon.className = "portal-status-icon";
    badgeIcon.setAttribute("aria-hidden", "true");
    badgeIcon.innerHTML = shipmentProgressIndex(status) >= 2
        ? `<svg viewBox="0 0 24 24"><path d="M2.5 7h11v10h-11zM13.5 10h4l4 4v3h-8z"/><circle cx="7" cy="18" r="2"/><circle cx="18" cy="18" r="2"/></svg>`
        : `<svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="8.5"/><path d="M12 7v5l3 2"/></svg>`;
    const badgeText = document.createElement("span");
    badgeText.textContent = statusLabel(status);
    badge.append(badgeIcon, badgeText);
    top.append(titleGroup, badge);
    card.appendChild(top);

    const summary = document.createElement("div");
    summary.className = "portal-order-summary";

    const products = document.createElement("section");
    products.className = "portal-order-summary-cell portal-order-products-cell";
    const productsLabel = document.createElement("strong");
    productsLabel.className = "portal-order-summary-label";
    productsLabel.textContent = ShopShip.t("Products");
    const itemList = document.createElement("ul");
    itemList.className = "portal-item-list portal-order-products";
    (order.items || []).forEach(item => {
        const row = document.createElement("li");
        row.textContent = `${item.productName || ShopShip.t("Product")} × ${item.quantity}`;
        itemList.appendChild(row);
    });
    products.append(productsLabel, itemList);

    const totalCell = document.createElement("section");
    totalCell.className = "portal-order-summary-cell portal-order-total-cell";
    const totalLabel = document.createElement("strong");
    totalLabel.className = "portal-order-summary-label";
    totalLabel.textContent = ShopShip.t("Order total");
    const total = document.createElement("div");
    total.className = "portal-order-total";
    const totalAmount = document.createElement("strong");
    totalAmount.textContent = money(order.totalAmount);
    total.appendChild(totalAmount);
    totalCell.append(totalLabel, total);

    const addressCell = document.createElement("section");
    addressCell.className = "portal-order-summary-cell portal-order-address-cell";
    const addressLabel = document.createElement("strong");
    addressLabel.className = "portal-order-summary-label";
    addressLabel.textContent = ShopShip.t("Delivery address");
    const address = document.createElement("p");
    address.className = "portal-order-address";
    const addressIcon = document.createElement("span");
    addressIcon.className = "portal-address-icon";
    addressIcon.setAttribute("aria-hidden", "true");
    addressIcon.innerHTML = `<svg viewBox="0 0 24 24"><path d="M19 10c0 5-7 11-7 11S5 15 5 10a7 7 0 1 1 14 0Z"/><circle cx="12" cy="10" r="2.3"/></svg>`;
    const addressText = document.createElement("span");
    addressText.textContent = `${order.shippingStreet || ""}, ${order.shippingCity || ""} ${order.shippingPostalCode || ""}, ${order.shippingCountry || "BA"}`;
    address.append(addressIcon, addressText);
    addressCell.append(addressLabel, address);
    const actionCell = document.createElement("section");
    actionCell.className = "portal-order-summary-cell portal-order-action-cell";
    if (returnRequest) {
        const statusBox = document.createElement("p");
        statusBox.className = "portal-return-existing";
        statusBox.textContent = `${ShopShip.t("Return request")}: ${statusLabel(returnRequest.status)}${returnRequest.reason ? ` · ${ShopShip.t(returnRequest.reason)}` : ""}`;
        actionCell.appendChild(statusBox);
    } else if (shipment && String(status).toLowerCase() === "delivered") {
        actionCell.appendChild(renderReturnForm(order, remainingReturnDays(deliveredEvent(events)?.eventDate)));
    } else if (shipment) {
        actionCell.appendChild(renderReturnForm(order, null, true));
    } else {
        actionCell.appendChild(renderUnavailableReturnAction());
    }
    summary.append(products, totalCell, addressCell, actionCell);
    card.appendChild(summary);
    return card;
}

async function loadCustomerOrders() {
    const [orders, requests] = await Promise.all([
        ShopShip.api("/api/orders"),
        ShopShip.api("/api/returns")
    ]);
    const requestsByOrder = new Map();
    requests.forEach(request => {
        const orderId = Number(request.orderId);
        if (!requestsByOrder.has(orderId)) requestsByOrder.set(orderId, request);
    });
    const cards = await Promise.all(orders.map(async order => {
        const shipments = await ShopShip.api(`/api/shipments/by-order/${order.id}`);
        const latest = [...shipments].sort((a, b) => Number(b.id) - Number(a.id))[0] || null;
        const events = latest ? await ShopShip.api(`/api/shipments/${latest.id}/events`) : [];
        return renderOrderCard(order, latest, events, requestsByOrder.get(Number(order.id)));
    }));
    customerOrders.replaceChildren();
    if (!cards.length) {
        customerOrders.innerHTML = `<div class="portal-empty">${ShopShip.t("You have no orders yet.")}</div>`;
        return;
    }
    cards.forEach(card => customerOrders.appendChild(card));
}

async function loadProducts() {
    products = await ShopShip.api("/api/products/active");
    productSelect.replaceChildren(new Option(ShopShip.t("Choose a product"), ""));
    products.forEach(product => {
        productSelect.appendChild(new Option(
            `${product.name} — ${money(product.price)}`,
            String(product.id)));
    });
    if (!products.length) {
        productSelect.replaceChildren(new Option(ShopShip.t("No products are available"), ""));
        document.getElementById("placeOrderButton").disabled = true;
    }
}

function positiveDefault(value, fallback) {
    const number = Number(value);
    return Number.isFinite(number) && number > 0 ? number : fallback;
}

function updateWeightMetricHint() {
    const ounces = Number(weightInput.value);
    const hint = document.getElementById("weightMetricHint");
    hint.textContent = Number.isFinite(ounces) && ounces > 0
        ? `${ounces} oz ≈ ${(ounces * 0.0283495).toFixed(1)} kg`
        : "";
}

function applyParcelDefaults(product = null) {
    defaultWeightPerItem = positiveDefault(product?.defaultWeightOunces, parcelDefaults.weightOunces);
    const quantity = Math.max(1, Number(quantityInput.value) || 1);
    weightEditedByCustomer = false;
    weightInput.value = String(Number((defaultWeightPerItem * quantity).toFixed(2)));
    customerOrderForm.elements.namedItem("lengthInches").value =
        String(positiveDefault(product?.defaultLengthInches, parcelDefaults.lengthInches));
    customerOrderForm.elements.namedItem("widthInches").value =
        String(positiveDefault(product?.defaultWidthInches, parcelDefaults.widthInches));
    customerOrderForm.elements.namedItem("heightInches").value =
        String(positiveDefault(product?.defaultHeightInches, parcelDefaults.heightInches));
    updateWeightMetricHint();
}

productSelect.addEventListener("change", () => {
    const product = products.find(item => String(item.id) === productSelect.value);
    applyParcelDefaults(product || null);
});

quantityInput.addEventListener("input", () => {
    if (!weightEditedByCustomer) {
        const quantity = Math.max(1, Number(quantityInput.value) || 1);
        weightInput.value = String(Number((defaultWeightPerItem * quantity).toFixed(2)));
    }
    updateWeightMetricHint();
});

weightInput.addEventListener("input", () => {
    weightEditedByCustomer = true;
    updateWeightMetricHint();
});

customerOrderForm.addEventListener("submit", async event => {
    event.preventDefault();
    const values = new FormData(customerOrderForm);
    const button = document.getElementById("placeOrderButton");
    button.disabled = true;
    try {
        const created = await ShopShip.api("/api/orders", {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify({
                shippingName: String(values.get("shippingName") || "").trim(),
                shippingPhone: String(values.get("shippingPhone") || "").trim() || null,
                shippingStreet: String(values.get("shippingStreet") || "").trim(),
                shippingCity: String(values.get("shippingCity") || "").trim(),
                shippingPostalCode: String(values.get("shippingPostalCode") || "").trim(),
                shippingCountry: "BA",
                weightOunces: Number(values.get("weightOunces")),
                lengthInches: Number(values.get("lengthInches")),
                widthInches: Number(values.get("widthInches")),
                heightInches: Number(values.get("heightInches")),
                items: [{productId: Number(values.get("productId")), quantity: Number(values.get("quantity"))}]
            })
        });
        customerOrderForm.reset();
        applyParcelDefaults();
        document.getElementById("shippingName").value = ShopShip.currentUser?.fullName || "";
        portalMessageText(`Order created: #${created.id}`, "success");
        try {
            await loadCustomerOrders();
        } catch (error) {
            portalMessageText(`Order created, but the order list could not refresh: ${error.message}`, "error");
        }
    } catch (error) {
        portalMessageText(error.message, "error");
    } finally {
        button.disabled = false;
    }
});

document.getElementById("refreshOrdersButton").addEventListener("click", async event => {
    event.currentTarget.disabled = true;
    try {
        await loadCustomerOrders();
    } catch (error) {
        portalMessageText(error.message, "error");
    } finally {
        event.currentTarget.disabled = false;
    }
});

ShopShipReady.then(async user => {
    if (user?.role !== "USER") return;
    ShopShip.currentUser = user;
    document.getElementById("customerName").textContent = user.fullName || user.email;
    document.getElementById("shippingName").value = user.fullName || "";
    updateWeightMetricHint();
    try {
        await Promise.all([loadProducts(), loadCustomerOrders()]);
    } catch (error) {
        portalMessageText(error.message, "error");
        customerOrders.innerHTML = `<div class="portal-empty">${ShopShip.t("Your portal could not be loaded.")}</div>`;
    }
});
