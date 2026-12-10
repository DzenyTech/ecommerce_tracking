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

function renderReturnForm(order, daysLeft) {
    const wrapper = document.createElement("div");
    wrapper.className = "portal-return-box";
    if (daysLeft === null) {
        wrapper.textContent = ShopShip.t("Delivery date is not available yet.");
        return wrapper;
    }
    const note = document.createElement("p");
    note.className = daysLeft > 0 ? "return-deadline-open" : "return-deadline-closed";
    note.textContent = daysLeft > 0
        ? `${ShopShip.t("Return period remaining")}: ${daysLeft} ${ShopShip.t(daysLeft === 1 ? "day" : "days")}.`
        : ShopShip.t("The 14-day return period has ended.");
    wrapper.appendChild(note);
    if (daysLeft <= 0) return wrapper;

    const form = document.createElement("form");
    form.className = "customer-return-form";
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
        <button class="portal-secondary-button" type="submit">${ShopShip.t("Request return")}</button>
    `;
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
    wrapper.appendChild(form);
    return wrapper;
}

function renderOrderCard(order, shipment, events, returnRequest) {
    const card = document.createElement("article");
    card.className = "customer-order-card";
    const status = shipment?.status || order.status || "PENDING";
    const top = document.createElement("div");
    top.className = "customer-order-top";
    const heading = document.createElement("div");
    const orderId = document.createElement("span");
    orderId.className = "portal-order-id";
    orderId.textContent = `ORDER #${order.id}`;
    const created = document.createElement("p");
    created.textContent = dateTime(order.createdAt);
    heading.append(orderId, created);
    const badge = document.createElement("span");
    badge.className = `portal-status status-${String(status).toLowerCase().replaceAll("_", "-")}`;
    badge.textContent = statusLabel(status);
    top.append(heading, badge);
    card.appendChild(top);

    const itemList = document.createElement("ul");
    itemList.className = "portal-item-list";
    (order.items || []).forEach(item => {
        const row = document.createElement("li");
        const itemName = document.createElement("span");
        itemName.textContent = `${item.productName || ShopShip.t("Product")} × ${item.quantity}`;
        const itemTotal = document.createElement("strong");
        itemTotal.textContent = money(Number(item.unitPrice || 0) * Number(item.quantity || 0));
        row.append(itemName, itemTotal);
        itemList.appendChild(row);
    });
    card.appendChild(itemList);

    const total = document.createElement("div");
    total.className = "portal-order-total";
    const totalLabel = document.createElement("span");
    totalLabel.textContent = ShopShip.t("Order total");
    const totalAmount = document.createElement("strong");
    totalAmount.textContent = money(order.totalAmount);
    total.append(totalLabel, totalAmount);
    card.appendChild(total);

    const address = document.createElement("p");
    address.className = "portal-order-address";
    address.textContent = `${order.shippingStreet || ""}, ${order.shippingCity || ""} ${order.shippingPostalCode || ""}, ${order.shippingCountry || "BA"}`;
    card.appendChild(address);

    if (shipment) {
        const tracking = document.createElement("section");
        tracking.className = "portal-tracking-panel";
        const title = document.createElement("strong");
        title.textContent = ShopShip.t("EasyPost tracking");
        const latestEvent = events[events.length - 1];
        const update = document.createElement("p");
        const latestDetail = latestEvent?.message || latestEvent?.statusDetail || ShopShip.t("No carrier scan has been received yet.");
        update.textContent = `${ShopShip.t("Latest location or status update")}: ${latestDetail}`;
        const updatedAt = document.createElement("small");
        updatedAt.textContent = `${ShopShip.t("Last update")}: ${dateTime(latestEvent?.eventDate || shipment.createdAt)}`;
        tracking.append(title, update, updatedAt);
        const actions = document.createElement("div");
        actions.className = "portal-tracking-actions";
        if (shipment.trackingCode) {
            const code = document.createElement("span");
            code.className = "portal-tracking-code";
            code.textContent = shipment.trackingCode;
            actions.appendChild(code);
        }
        if (shipment.trackingUrl) {
            const link = document.createElement("a");
            link.href = shipment.trackingUrl;
            link.target = "_blank";
            link.rel = "noopener noreferrer";
            link.textContent = `${ShopShip.t("Track package")} →`;
            actions.appendChild(link);
        }
        tracking.appendChild(actions);
        card.appendChild(tracking);
    }

    if (returnRequest) {
        const statusBox = document.createElement("p");
        statusBox.className = "portal-return-existing";
        statusBox.textContent = `${ShopShip.t("Return request")}: ${statusLabel(returnRequest.status)}${returnRequest.reason ? ` · ${ShopShip.t(returnRequest.reason)}` : ""}`;
        card.appendChild(statusBox);
    } else if (String(status).toLowerCase() === "delivered") {
        card.appendChild(renderReturnForm(order, remainingReturnDays(deliveredEvent(events)?.eventDate)));
    }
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
