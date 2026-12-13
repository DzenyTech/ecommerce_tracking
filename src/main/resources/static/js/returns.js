const returnsMessage = document.getElementById("returnsMessage");
const returnRequestsBody = document.getElementById("returnRequestsBody");
const returnsEmpty = document.getElementById("returnsEmpty");
let returnRequests = [];

function showReturnsMessage(message, kind = "info") {
    returnsMessage.textContent = ShopShip.t(message);
    returnsMessage.dataset.kind = kind;
    returnsMessage.hidden = !message;
}

function returnStatus(status) {
    const raw = String(status || "REQUESTED").toUpperCase();
    return {
        label: ShopShip.t(raw),
        className: `return-status-${raw.toLowerCase().replaceAll("_", "-")}`
    };
}

function requestDate(value) {
    if (!value) return "—";
    const date = new Date(value);
    return Number.isNaN(date.getTime())
        ? "—"
        : new Intl.DateTimeFormat(ShopShip.language === "BS" ? "bs-BA" : "en-US", {dateStyle: "medium", timeStyle: "short"}).format(date);
}

function makeReturnCell(value) {
    const cell = document.createElement("td");
    cell.textContent = value || "—";
    return cell;
}

function actionButton(label, action, className = "return-action-button") {
    const button = document.createElement("button");
    button.type = "button";
    button.className = className;
    button.textContent = ShopShip.t(label);
    button.addEventListener("click", action);
    return button;
}

function actionLink(label, url) {
    const link = document.createElement("a");
    link.className = "return-action-button";
    link.textContent = ShopShip.t(label);
    link.href = url;
    link.target = "_blank";
    link.rel = "noopener noreferrer";
    return link;
}

function renderRates(row, request, response) {
    const detailsRow = document.createElement("tr");
    detailsRow.className = "return-rates-row";
    const cell = document.createElement("td");
    cell.colSpan = 7;
    const panel = document.createElement("div");
    panel.className = "return-rates-panel";
    const heading = document.createElement("h3");
    heading.textContent = ShopShip.t("Available return rates");
    panel.appendChild(heading);
    const rates = Array.isArray(response.rates) ? response.rates : [];
    if (!rates.length) {
        const empty = document.createElement("p");
        empty.textContent = ShopShip.t("EasyPost returned no rates for this package.");
        panel.appendChild(empty);
    } else {
        rates.forEach(rate => {
            const rateCard = document.createElement("div");
            rateCard.className = "return-rate-card";
            const details = document.createElement("div");
            const carrier = document.createElement("strong");
            carrier.textContent = rate.carrier || "Carrier";
            const service = document.createElement("span");
            service.textContent = rate.service || "Standard";
            details.append(carrier, service);
            const price = document.createElement("strong");
            price.textContent = new Intl.NumberFormat(undefined, {style: "currency", currency: rate.currency || "USD"}).format(Number(rate.rate || 0));
            const buy = actionButton("Buy return label", async () => {
                buy.disabled = true;
                try {
                    await ShopShip.api(`/api/shipments/${response.shipment.id}/buy`, {
                        method: "POST",
                        headers: {"Content-Type": "application/json"},
                        body: JSON.stringify({rateId: rate.id})
                    });
                    showReturnsMessage("Return label purchased.", "success");
                    await loadReturnRequests();
                } catch (error) {
                    showReturnsMessage(error.message, "error");
                    buy.disabled = false;
                }
            }, "return-action-button primary");
            rateCard.append(details, price, buy);
            panel.appendChild(rateCard);
        });
    }
    cell.appendChild(panel);
    detailsRow.appendChild(cell);
    row.after(detailsRow);
}

async function recoverReturnRates(request, row) {
    try {
        const result = await ShopShip.api(`/api/shipments/${request.returnShipmentId}/rates`);
        renderRates(row, request, result);
    } catch (error) {
        showReturnsMessage(error.message, "error");
    }
}

function renderRequest(request) {
    const row = document.createElement("tr");
    row.dataset.orderId = String(request.orderId);
    row.dataset.requestId = String(request.id);
    row.appendChild(makeReturnCell(`RET-${request.id}`));
    const orderCell = makeReturnCell(`#${request.orderId}${request.originalShipmentId ? ` · SHP-${request.originalShipmentId}` : ""}`);
    if (request.customerName) {
        const customer = document.createElement("small");
        customer.textContent = request.customerName;
        orderCell.appendChild(customer);
    }
    row.appendChild(orderCell);
    row.appendChild(makeReturnCell(requestDate(request.requestedAt)));
    const reasonCell = document.createElement("td");
    const reason = document.createElement("strong");
    reason.textContent = request.reason || "—";
    const notes = document.createElement("small");
    notes.textContent = request.notes || "";
    reasonCell.append(reason, notes);
    row.appendChild(reasonCell);
    const statusCell = document.createElement("td");
    const badge = document.createElement("span");
    const status = returnStatus(request.status);
    badge.className = `return-status-badge ${status.className}`;
    badge.textContent = status.label;
    statusCell.appendChild(badge);
    row.appendChild(statusCell);
    const trackingCell = document.createElement("td");
    if (request.trackingCode) {
        const code = document.createElement("strong");
        code.className = "return-tracking-code";
        code.textContent = request.trackingCode;
        trackingCell.appendChild(code);
    } else {
        trackingCell.textContent = "—";
    }
    row.appendChild(trackingCell);
    const actions = document.createElement("td");
    const actionGroup = document.createElement("div");
    actionGroup.className = "return-action-group";
    if (request.trackingUrl) actionGroup.appendChild(actionLink("Track →", request.trackingUrl));
    if (request.labelUrl) actionGroup.appendChild(actionLink("Label", request.labelUrl));
    if (["REQUESTED", "PENDING"].includes(String(request.status).toUpperCase())) {
        const approve = actionButton("Create return", async () => {
            approve.disabled = true;
            try {
                const updated = await ShopShip.api(`/api/returns/${request.id}/approve`, {method: "POST"});
                showReturnsMessage("Return shipment created. Choose a rate to purchase its label.", "success");
                await loadReturnRequests();
                const refreshedRow = returnRequestsBody.querySelector(`tr[data-request-id="${request.id}"]`);
                if (refreshedRow) await recoverReturnRates(updated, refreshedRow);
            } catch (error) {
                showReturnsMessage(error.message, "error");
                approve.disabled = false;
            }
        }, "return-action-button primary");
        actionGroup.appendChild(approve);
        actionGroup.appendChild(actionButton("Reject", async () => {
            if (!window.confirm(ShopShip.t("Reject this return request?"))) return;
            try {
                await ShopShip.api(`/api/returns/${request.id}/reject`, {method: "POST"});
                showReturnsMessage("Return request rejected.", "success");
                await loadReturnRequests();
            } catch (error) {
                showReturnsMessage(error.message, "error");
            }
        }, "return-action-button reject"));
    } else if (request.status === "APPROVED" && request.returnShipmentId && !request.trackingCode) {
        actionGroup.appendChild(actionButton("Resume label purchase", () => recoverReturnRates(request, row)));
    }
    actions.appendChild(actionGroup);
    row.appendChild(actions);
    return row;
}

function updateReturnStats() {
    document.getElementById("requestedCount").textContent =
        String(returnRequests.filter(item => ["REQUESTED", "PENDING"].includes(String(item.status).toUpperCase())).length);
    document.getElementById("approvedCount").textContent =
        String(returnRequests.filter(item => ["APPROVED", "LABEL_GENERATED"].includes(String(item.status).toUpperCase())).length);
    document.getElementById("labelsCount").textContent =
        String(returnRequests.filter(item => item.status === "LABEL_GENERATED").length);
    document.getElementById("rejectedCount").textContent =
        String(returnRequests.filter(item => item.status === "REJECTED").length);
}

async function loadReturnRequests() {
    returnsEmpty.hidden = true;
    const response = await ShopShip.api("/api/returns");
    if (!Array.isArray(response)) throw new Error("The server returned an invalid return request list.");
    returnRequests = response;
    updateReturnStats();
    document.getElementById("returnsCount").textContent =
        `${response.length} ${ShopShip.t(response.length === 1 ? "return request" : "return requests")}`;
    returnRequestsBody.replaceChildren();
    if (!response.length) {
        returnsEmpty.hidden = false;
        returnRequestsBody.innerHTML = `<tr><td colspan="7">${ShopShip.t("No return requests have been submitted.")}</td></tr>`;
        return;
    }
    const queryOrderId = new URLSearchParams(location.search).get("orderId");
    response.forEach(request => {
        const row = renderRequest(request);
        if (queryOrderId && String(request.orderId) === queryOrderId) row.classList.add("return-highlight");
        returnRequestsBody.appendChild(row);
    });
    if (queryOrderId) {
        document.querySelector(".return-highlight")?.scrollIntoView({behavior: "smooth", block: "center"});
    }
}

document.getElementById("refreshReturns").addEventListener("click", async event => {
    event.currentTarget.disabled = true;
    try {
        await loadReturnRequests();
        showReturnsMessage("");
    } catch (error) {
        showReturnsMessage(error.message, "error");
    } finally {
        event.currentTarget.disabled = false;
    }
});

ShopShipReady.then(user => {
    if (user?.role !== "ADMIN") return;
    loadReturnRequests().catch(error => {
        showReturnsMessage(error.message, "error");
        returnRequestsBody.innerHTML = `<tr><td colspan="7">${ShopShip.t("Return requests could not be loaded.")}</td></tr>`;
    });
});
