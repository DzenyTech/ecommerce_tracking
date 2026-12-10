package ba.edu.ecommerce_pracenje.shipment.service;

import ba.edu.ecommerce_pracenje.common.exception.ResourceNotFoundException;
import ba.edu.ecommerce_pracenje.customer.repository.CustomerRepository;
import ba.edu.ecommerce_pracenje.order.entity.CustomerOrder;
import ba.edu.ecommerce_pracenje.order.repository.CustomerOrderRepository;
import ba.edu.ecommerce_pracenje.returns.repository.ReturnRequestRepository;
import ba.edu.ecommerce_pracenje.shipment.dto.CreateShipmentRequest;
import ba.edu.ecommerce_pracenje.shipment.dto.ShipmentResponse;
import ba.edu.ecommerce_pracenje.shipment.dto.TrackingEventResponse;
import ba.edu.ecommerce_pracenje.shipment.entity.Shipment;
import ba.edu.ecommerce_pracenje.shipment.entity.TrackingEvent;
import ba.edu.ecommerce_pracenje.shipment.repository.ShipmentRepository;
import ba.edu.ecommerce_pracenje.shipment.repository.TrackingEventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Locale;

@Service
public class ShipmentService {
    private static final String LOCAL_RATE_PREFIX = "LOCAL-";
    private static final SecureRandom TRACKING_RANDOM = new SecureRandom();
    private static final List<LocalCarrierRate> BOSNIAN_RATES = List.of(
            new LocalCarrierRate("BH-POSTA", "BH Pošta", "Brza pošta", new BigDecimal("8.50"), 2),
            new LocalCarrierRate("EUROEXPRESS", "EuroExpress", "Standardna dostava", new BigDecimal("11.00"), 2),
            new LocalCarrierRate("X-EXPRESS", "X Express", "Standardna dostava", new BigDecimal("10.00"), 2));

    private final ShipmentRepository shipments;
    private final TrackingEventRepository events;
    private final CustomerOrderRepository orders;
    private final CustomerRepository customers;
    private final EasyPostClient easyPost;
    private final ReturnRequestRepository returnRequests;

    @Value("${easypost.sender.name:EasyShip}")
    private String senderName;
    @Value("${easypost.sender.street:}")
    private String senderStreet;
    @Value("${easypost.sender.city:}")
    private String senderCity;
    @Value("${easypost.sender.state:}")
    private String senderState;
    @Value("${easypost.sender.zip:}")
    private String senderZip;
    @Value("${easypost.sender.country:US}")
    private String senderCountry;
    @Value("${easypost.sender.phone:}")
    private String senderPhone;
    @Value("${easypost.sender.email:}")
    private String senderEmail;

    public ShipmentService(
            ShipmentRepository shipments,
            TrackingEventRepository events,
            CustomerOrderRepository orders,
            CustomerRepository customers,
            EasyPostClient easyPost,
            ReturnRequestRepository returnRequests) {
        this.shipments = shipments;
        this.events = events;
        this.orders = orders;
        this.customers = customers;
        this.easyPost = easyPost;
        this.returnRequests = returnRequests;
    }

    @Transactional
    public Map<String, Object> create(CreateShipmentRequest request) {
        CustomerOrder order = findOrder(request.orderId());
        Map<String, Object> toAddress = customerAddress(order);
        Map<String, Object> fromAddress = senderAddress();
        Map<String, Object> parcel = parcel(request, order);
        return createShipment(order, fromAddress, toAddress, parcel, false, null);
    }

    @Transactional
    public ShipmentResponse createAndBuyReturn(Shipment originalShipment) {
        Map<String, Object> fromAddress;
        Map<String, Object> toAddress;
        Map<String, Object> parcel;
        if (originalShipment.getEasyPostShipmentId() == null) {
            fromAddress = customerAddress(originalShipment.getOrder());
            toAddress = senderAddress();
            parcel = parcelFromOrder(originalShipment.getOrder());
        } else {
            JsonNode original = easyPost.retrieve(originalShipment.getEasyPostShipmentId());
            fromAddress = addressFrom(original.path("to_address"));
            toAddress = addressFrom(original.path("from_address"));
            parcel = parcelFrom(original.path("parcel"));
        }

        ShipmentCreation created = createShipmentRecord(
                originalShipment.getOrder(),
                fromAddress,
                toAddress,
                parcel,
                true,
                originalShipment);

        String cheapestRateId = null;
        BigDecimal cheapestAmount = null;
        for (Map<String, Object> rate : created.rates()) {
            Object rateId = rate.get("id");
            Object rateValue = rate.get("rate");
            if (rateId == null || rateValue == null) {
                continue;
            }
            BigDecimal amount;
            try {
                amount = new BigDecimal(rateValue.toString());
            } catch (NumberFormatException exception) {
                continue;
            }
            if (amount.signum() < 0 || (cheapestAmount != null && amount.compareTo(cheapestAmount) >= 0)) {
                continue;
            }
            cheapestAmount = amount;
            cheapestRateId = rateId.toString();
        }
        if (cheapestRateId == null) {
            throw new IllegalStateException("EasyPost returned no purchasable rates for the return shipment.");
        }
        return buy(created.shipment().getId(), cheapestRateId);
    }

    private Map<String, Object> addressFrom(JsonNode address) {
        if (!address.isObject()) {
            throw new IllegalStateException("EasyPost did not return the original shipment address.");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (String field : List.of(
                "name", "company", "street1", "street2", "city", "state", "zip",
                "country", "phone", "email", "residential")) {
            JsonNode value = address.path(field);
            if (value.isMissingNode() || value.isNull() || value.asText().isBlank()) {
                continue;
            }
            result.put(field, "residential".equals(field) ? value.asBoolean() : value.asText());
        }
        if (!result.containsKey("street1") || !result.containsKey("city")
                || !result.containsKey("zip") || !result.containsKey("country")) {
            throw new IllegalStateException("EasyPost returned an incomplete address for the original shipment.");
        }
        String country = countryCode(result.get("country").toString());
        result.put("country", country);
        if ("BA".equals(country)) {
            result.remove("state");
            result.put("zip", normalizeBosnianPostalCode(result.get("zip").toString()));
            Object phone = result.get("phone");
            if (phone == null) {
                throw new IllegalStateException("A phone number is required for a Bosnia and Herzegovina address.");
            }
            result.put("phone", normalizeBosnianPhone(phone.toString()));
        }
        return result;
    }

    private Map<String, Object> parcelFromOrder(CustomerOrder order) {
        return parcel(
                new CreateShipmentRequest(
                        order.getId(),
                        order.getWeightOunces(),
                        order.getLengthInches(),
                        order.getWidthInches(),
                        order.getHeightInches()),
                order);
    }

    private Map<String, Object> parcelFrom(JsonNode parcel) {
        if (!parcel.isObject()) {
            throw new IllegalStateException("EasyPost did not return the parcel for the original shipment.");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        JsonNode predefinedPackage = parcel.path("predefined_package");
        if (!predefinedPackage.isMissingNode() && !predefinedPackage.isNull()
                && !predefinedPackage.asText().isBlank()) {
            result.put("predefined_package", predefinedPackage.asText());
        }
        for (String field : List.of("weight", "length", "width", "height")) {
            JsonNode value = parcel.path(field);
            if (value.isMissingNode() || value.isNull() || value.asText().isBlank()) {
                continue;
            }
            result.put(field, new BigDecimal(value.asText()));
        }
        if (!result.containsKey("weight")
                || (!result.containsKey("predefined_package")
                && (!result.containsKey("length") || !result.containsKey("width") || !result.containsKey("height")))) {
            throw new IllegalStateException("EasyPost returned incomplete parcel dimensions for the original shipment.");
        }
        return result;
    }

    private Map<String, Object> createShipment(
            CustomerOrder order,
            Map<String, Object> fromAddress,
            Map<String, Object> toAddress,
            Map<String, Object> parcel,
            boolean isReturn,
            Shipment parentShipment) {
        ShipmentCreation created = createShipmentRecord(
                order, fromAddress, toAddress, parcel, isReturn, parentShipment);
        return Map.of(
                "shipment", ShipmentResponse.from(created.shipment()),
                "rates", created.rates());
    }

    private ShipmentCreation createShipmentRecord(
            CustomerOrder order,
            Map<String, Object> fromAddress,
            Map<String, Object> toAddress,
            Map<String, Object> parcel,
            boolean isReturn,
            Shipment parentShipment) {
        if (isDomesticBosnia(fromAddress, toAddress)) {
            return createLocalShipmentRecord(order, isReturn, parentShipment);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to_address", toAddress);
        payload.put("from_address", fromAddress);
        payload.put("parcel", parcel);
        if (isReturn) {
            payload.put("is_return", true);
        }

        JsonNode remote = easyPost.createShipment(payload);
        String easyPostId = text(remote, "id");
        if (easyPostId == null || easyPostId.isBlank()) {
            throw new IllegalStateException("EasyPost returned a shipment without an ID.");
        }

        Shipment shipment = new Shipment();
        shipment.setOrder(order);
        shipment.setEasyPostShipmentId(easyPostId);
        shipment.setStatus("RATES_AVAILABLE");
        shipment.setReturn(isReturn);
        shipment.setParentShipment(parentShipment);
        shipment = shipments.save(shipment);

        List<Map<String, Object>> rates = mapRates(remote);

        return new ShipmentCreation(shipment, rates);
    }

    private ShipmentCreation createLocalShipmentRecord(
            CustomerOrder order,
            boolean isReturn,
            Shipment parentShipment) {
        Shipment shipment = new Shipment();
        shipment.setOrder(order);
        shipment.setStatus("RATES_AVAILABLE");
        shipment.setReturn(isReturn);
        shipment.setParentShipment(parentShipment);
        shipment = shipments.save(shipment);
        if (shipment.getId() == null) {
            throw new IllegalStateException("The local shipment was not assigned a database ID.");
        }
        return new ShipmentCreation(shipment, localRates(shipment.getId()));
    }

    private List<Map<String, Object>> localRates(Long shipmentId) {
        return BOSNIAN_RATES.stream().map(rate -> {
            Map<String, Object> rateView = new LinkedHashMap<>();
            rateView.put("id", localRateId(shipmentId, rate));
            rateView.put("carrier", rate.carrier());
            rateView.put("service", rate.service());
            rateView.put("rate", rate.price().toPlainString());
            rateView.put("currency", "BAM");
            rateView.put("deliveryDays", rate.deliveryDays());
            rateView.put("local", true);
            return rateView;
        }).toList();
    }

    private String localRateId(Long shipmentId, LocalCarrierRate rate) {
        return LOCAL_RATE_PREFIX + shipmentId + "-" + rate.code();
    }

    private record LocalCarrierRate(
            String code,
            String carrier,
            String service,
            BigDecimal price,
            int deliveryDays) {}

    private boolean isDomesticBosnia(Map<String, Object> fromAddress, Map<String, Object> toAddress) {
        return "BA".equals(fromAddress.get("country")) && "BA".equals(toAddress.get("country"));
    }

    private List<Map<String, Object>> mapRates(JsonNode remote) {
        List<Map<String, Object>> rates = new ArrayList<>();
        for (JsonNode rate : remote.path("rates")) {
            Map<String, Object> rateView = new LinkedHashMap<>();
            rateView.put("id", text(rate, "id"));
            rateView.put("carrier", text(rate, "carrier"));
            rateView.put("service", text(rate, "service"));
            rateView.put("rate", text(rate, "rate"));
            rateView.put("currency", text(rate, "currency"));
            rateView.put("deliveryDays", rate.path("delivery_days").isNumber()
                    ? rate.path("delivery_days").asInt()
                    : null);
            rates.add(rateView);
        }
        return rates;
    }

    private record ShipmentCreation(Shipment shipment, List<Map<String, Object>> rates) {}

    private CustomerOrder findOrder(Long orderId) {
        return orders.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
    }

    private Map<String, Object> customerAddress(CustomerOrder order) {
        var customer = customers.findById(order.getCustomer().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        String phone = order.getShippingPhone();
        if (phone == null || phone.isBlank()) {
            phone = customer.getPhone();
        }
        return address(
                order.getShippingName(),
                order.getShippingStreet(),
                order.getShippingCity(),
                order.getShippingState(),
                order.getShippingPostalCode(),
                order.getShippingCountry(),
                phone,
                customer.getEmail());
    }

    private Map<String, Object> senderAddress() {
        if (senderStreet.isBlank() || senderCity.isBlank() || senderZip.isBlank()) {
            throw new IllegalStateException(
                    "Configure EasyPost sender street, city and ZIP code in environment variables.");
        }
        return address(
                senderName,
                senderStreet,
                senderCity,
                senderState,
                senderZip,
                senderCountry,
                senderPhone,
                senderEmail);
    }

    private Map<String, Object> parcel(CreateShipmentRequest request, CustomerOrder order) {
        BigDecimal weight = request.weightOunces() == null ? order.getWeightOunces() : request.weightOunces();
        BigDecimal length = request.lengthInches() == null ? order.getLengthInches() : request.lengthInches();
        BigDecimal width = request.widthInches() == null ? order.getWidthInches() : request.widthInches();
        BigDecimal height = request.heightInches() == null ? order.getHeightInches() : request.heightInches();
        if (weight == null || length == null || width == null || height == null) {
            throw new IllegalArgumentException(
                    "Weight and package dimensions are required on the shipment request or order.");
        }
        return Map.of(
                "weight", weight,
                "length", length,
                "width", width,
                "height", height);
    }

    private Map<String, Object> address(
            String name,
            String street,
            String city,
            String state,
            String zip,
            String country,
            String phone,
            String email) {
        String normalizedCountry = countryCode(country);
        String normalizedState = state == null ? "" : state.trim();
        String normalizedZip = zip == null ? "" : zip.trim();
        String normalizedPhone = phone == null ? "" : phone.trim();
        if ("BA".equals(normalizedCountry)) {
            normalizedState = "";
            normalizedZip = normalizeBosnianPostalCode(normalizedZip);
            normalizedPhone = normalizeBosnianPhone(normalizedPhone);
        } else if ("US".equals(normalizedCountry)) {
            if (!normalizedState.matches("(?i)[a-z]{2}")) {
                throw new IllegalArgumentException(
                        "A two-letter state code is required for US shipping addresses.");
            }
            normalizedState = normalizedState.toUpperCase(Locale.ROOT);
        }

        Map<String, Object> address = new LinkedHashMap<>();
        address.put("name", name);
        address.put("street1", street);
        address.put("city", city);
        if (!normalizedState.isBlank()) {
            address.put("state", normalizedState);
        }
        address.put("zip", normalizedZip);
        address.put("country", normalizedCountry);
        if (!normalizedPhone.isBlank()) {
            address.put("phone", normalizedPhone);
        }
        if (email != null && !email.isBlank()) {
            address.put("email", email);
        }
        return address;
    }

    private String normalizeBosnianPostalCode(String postalCode) {
        String normalized = postalCode == null ? "" : postalCode.trim();
        if (!normalized.matches("\\d{5}")) {
            throw new IllegalArgumentException(
                    "Bosnia and Herzegovina postal codes must contain five digits.");
        }
        return normalized;
    }

    private String normalizeBosnianPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException(
                    "A phone number in international format is required for a Bosnia and Herzegovina address.");
        }
        String normalized = phone.replaceAll("[\\s().-]", "");
        if (normalized.startsWith("00")) {
            normalized = "+" + normalized.substring(2);
        } else if (normalized.startsWith("0")) {
            normalized = "+387" + normalized.substring(1);
        } else if (normalized.startsWith("387")) {
            normalized = "+" + normalized;
        }
        if (!normalized.matches("\\+387\\d{6,9}")) {
            throw new IllegalArgumentException(
                    "Bosnia and Herzegovina phone numbers must use international +387 format.");
        }
        return normalized;
    }

    private String countryCode(String country) {
        if (country == null || country.isBlank()) {
            throw new IllegalArgumentException("A two-letter country code or country name is required.");
        }
        String normalized = country.trim();
        if (normalized.length() == 2) {
            return normalized.toUpperCase(Locale.ROOT);
        }
        for (String code : Locale.getISOCountries()) {
            String displayName = new Locale("", code).getDisplayCountry(Locale.ENGLISH);
            if (displayName.equalsIgnoreCase(normalized)) {
                return code;
            }
        }
        throw new IllegalArgumentException("Unsupported country value for EasyPost: " + country);
    }

    @Transactional
    public ShipmentResponse buy(Long id, String rateId) {
        Shipment shipment = find(id);
        if (!"RATES_AVAILABLE".equals(shipment.getStatus())) {
            throw new IllegalArgumentException("Shipment must have available rates before purchasing a label.");
        }
        if (shipment.getEasyPostShipmentId() == null) {
            return buyLocal(shipment, rateId);
        }

        JsonNode currentShipment = easyPost.retrieve(shipment.getEasyPostShipmentId());
        boolean rateExists = false;
        for (JsonNode rate : currentShipment.path("rates")) {
            if (rateId.equals(text(rate, "id"))) {
                rateExists = true;
                break;
            }
        }
        if (!rateExists) {
            throw new IllegalArgumentException("The selected rate does not belong to this shipment.");
        }

        JsonNode bought = easyPost.buy(shipment.getEasyPostShipmentId(), rateId);
        shipment.setSelectedRateId(rateId);
        shipment.setTrackerId(text(bought, "tracker", "id"));
        shipment.setTrackingCode(text(bought, "tracking_code"));
        shipment.setTrackingUrl(text(bought, "tracker", "public_url"));
        shipment.setLabelUrl(text(bought, "postage_label", "label_url"));
        shipment.setCarrier(text(bought, "selected_rate", "carrier"));
        shipment.setService(text(bought, "selected_rate", "service"));
        shipment.setStatus(orDefault(text(bought, "tracker", "status"), "pre_transit"));
        applyTracker(shipment, bought.path("tracker"));
        Shipment saved = shipments.save(shipment);
        updateReturnRequestForPurchasedLabel(saved);
        return ShipmentResponse.from(saved);
    }

    private ShipmentResponse buyLocal(Shipment shipment, String rateId) {
        LocalCarrierRate selectedRate = BOSNIAN_RATES.stream()
                .filter(rate -> localRateId(shipment.getId(), rate).equals(rateId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "The selected local rate does not belong to this shipment."));

        shipment.setSelectedRateId(rateId);
        shipment.setCarrier(selectedRate.carrier());
        shipment.setService(selectedRate.service());
        shipment.setTrackingCode(generateLocalTrackingCode());
        shipment.setTrackingUrl("/api/shipments/" + shipment.getId() + "/track");
        shipment.setLabelUrl("/api/shipments/" + shipment.getId() + "/label");
        shipment.setStatus("PRE_TRANSIT");
        events.save(new TrackingEvent(
                shipment,
                "LOCAL-" + shipment.getId() + ":LABEL_CREATED",
                "pre_transit",
                "label_created",
                "Local demonstration label created by " + selectedRate.carrier() + ".",
                LocalDateTime.now()));

        Shipment saved = shipments.save(shipment);
        updateReturnRequestForPurchasedLabel(saved);
        return ShipmentResponse.from(saved);
    }

    private String generateLocalTrackingCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String trackingCode = "BA" + String.format(
                    Locale.ROOT,
                    "%012d",
                    TRACKING_RANDOM.nextLong(1_000_000_000_000L));
            if (shipments.findByTrackingCodeIgnoreCase(trackingCode).isEmpty()) {
                return trackingCode;
            }
        }
        throw new IllegalStateException("Could not allocate a unique local test tracking number.");
    }

    private void updateReturnRequestForPurchasedLabel(Shipment shipment) {
        if (shipment.isReturn()) {
            returnRequests.findByReturnShipment_Id(shipment.getId()).ifPresent(request -> {
                request.setStatus("LABEL_GENERATED");
                request.setProcessedAt(LocalDateTime.now());
                returnRequests.save(request);
            });
        }
    }

    @Transactional(readOnly = true)
    public String localTrackingDocument(Long id, Long customerId, boolean label) {
        Shipment shipment = find(id);
        if (customerId != null && !shipment.getOrder().getCustomer().getId().equals(customerId)) {
            throw new ResourceNotFoundException("Shipment not found: " + id);
        }
        if (shipment.getEasyPostShipmentId() != null || shipment.getTrackingCode() == null) {
            throw new ResourceNotFoundException("Local demonstration shipment not found: " + id);
        }
        if (label && (shipment.getLabelUrl() == null || shipment.getLabelUrl().isBlank())) {
            throw new ResourceNotFoundException("A label has not been purchased for shipment: " + id);
        }

        CustomerOrder order = shipment.getOrder();
        String title = label ? "Local demonstration shipping label" : "Local demonstration tracking";
        StringBuilder html = new StringBuilder("""
                <!doctype html>
                <html lang="en">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <title>%s</title>
                  <style>
                    body{margin:0;padding:32px;background:#eef2f7;color:#172b4d;font:16px Arial,sans-serif}
                    main{max-width:680px;margin:0 auto;padding:32px;background:white;border:2px solid #1765c1;border-radius:12px}
                    h1{margin-top:0;font-size:24px}dt{margin-top:18px;color:#68778c;font-size:12px;font-weight:bold;text-transform:uppercase}
                    dd{margin:6px 0 0;font-size:18px} .demo{padding:10px;background:#fff2dd;color:#855300;font-weight:bold}
                    button{margin-top:24px;padding:12px 18px;border:0;border-radius:8px;background:#1765c1;color:#fff;font-weight:bold;cursor:pointer}
                    @media print{body{padding:0;background:#fff}main{border:2px solid #000;border-radius:0}}
                  </style>
                </head>
                <body><main>
                  <p class="demo">DEMONSTRATION ONLY — NOT VALID POSTAGE</p>
                  <h1>%s</h1>
                  <dl>
                    <dt>Carrier / service</dt><dd>%s — %s</dd>
                    <dt>Test tracking number</dt><dd>%s</dd>
                    <dt>Recipient</dt><dd>%s</dd>
                    <dt>Ship to</dt><dd>%s, %s %s, BA</dd>
                    <dt>Status</dt><dd>%s</dd>
                  </dl>
                  %s
                </main></body></html>
                """.formatted(
                escapeHtml(title),
                escapeHtml(title),
                escapeHtml(shipment.getCarrier()),
                escapeHtml(shipment.getService()),
                escapeHtml(shipment.getTrackingCode()),
                escapeHtml(order.getShippingName()),
                escapeHtml(order.getShippingStreet()),
                escapeHtml(order.getShippingCity()),
                escapeHtml(order.getShippingPostalCode()),
                escapeHtml(shipment.getStatus()),
                label ? "<button onclick=\"window.print()\">Print demonstration label</button>" : ""));
        return html.toString();
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    @Transactional
    public ShipmentResponse createTestTracker(Long id, String carrier, String trackingCode) {
        Shipment shipment = find(id);
        JsonNode tracker = easyPost.createTracker(trackingCode, carrier);
        String trackerId = text(tracker, "id");
        if (trackerId == null || trackerId.isBlank()) {
            throw new IllegalStateException("EasyPost returned a tracker without an ID.");
        }
        shipment.setTrackerId(trackerId);
        shipment.setTrackingCode(orDefault(text(tracker, "tracking_code"), trackingCode));
        shipment.setTrackingUrl(text(tracker, "public_url"));
        applyTracker(shipment, tracker);
        return ShipmentResponse.from(shipments.save(shipment));
    }

    @Transactional(readOnly = true)
    public List<ShipmentResponse> all() {
        return shipments.findAll().stream().map(ShipmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ShipmentResponse> returnableOriginalShipments() {
        return returnableOriginalShipments(null);
    }

    @Transactional(readOnly = true)
    public List<ShipmentResponse> returnableOriginalShipments(Long customerId) {
        return shipments.findAllByIsReturnFalseAndTrackingCodeIsNotNullOrderByIdDesc().stream()
                .filter(shipment -> !shipment.getTrackingCode().isBlank()
                        && shipment.getLabelUrl() != null
                        && !shipment.getLabelUrl().isBlank()
                        && (customerId == null || shipment.getOrder().getCustomer().getId().equals(customerId)))
                .map(ShipmentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ShipmentResponse get(Long id) {
        return ShipmentResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> rates(Long id) {
        Shipment shipment = find(id);
        if (!shipment.isReturn()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Rate recovery is only available for return shipments.");
        }
        if (shipment.getEasyPostShipmentId() == null || shipment.getEasyPostShipmentId().isBlank()) {
            throw new IllegalStateException("Shipment has no EasyPost ID.");
        }
        JsonNode remote = easyPost.retrieve(shipment.getEasyPostShipmentId());
        return Map.of(
                "shipment", ShipmentResponse.from(shipment),
                "rates", mapRates(remote));
    }

    @Transactional(readOnly = true)
    public ShipmentResponse byTrackingCode(String code) {
        Shipment shipment = shipments.findByTrackingCodeIgnoreCase(code)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No shipment found for tracking code: " + code));
        return ShipmentResponse.from(shipment);
    }

    @Transactional(readOnly = true)
    public List<ShipmentResponse> byOrder(Long id) {
        return shipments.findByOrder_Id(id).stream().map(ShipmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ShipmentResponse> byOrderForCustomer(Long orderId, Long customerId) {
        CustomerOrder order = findOrder(orderId);
        if (order.getCustomer().getId() == null || !order.getCustomer().getId().equals(customerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found.");
        }
        return shipments.findByOrder_Id(orderId).stream().map(ShipmentResponse::from).toList();
    }

    @Transactional
    public List<TrackingEventResponse> refresh(Long id) {
        Shipment shipment = find(id);
        if (shipment.getEasyPostShipmentId() == null) {
            if (shipment.getTrackingCode() == null || shipment.getTrackingCode().isBlank()) {
                throw new IllegalArgumentException("Shipment has no tracking number.");
            }
            return history(id);
        }
        JsonNode remote = easyPost.retrieve(shipment.getEasyPostShipmentId());
        JsonNode tracker = remote.path("tracker");
        if (tracker.isMissingNode() || tracker.isNull()) {
            throw new IllegalStateException("EasyPost has not created a tracker for this shipment yet.");
        }
        applyTracker(shipment, tracker);
        shipments.save(shipment);
        return history(id);
    }

    @Transactional(readOnly = true)
    public List<TrackingEventResponse> history(Long id) {
        find(id);
        return events.findByShipment_IdOrderByEventDateAsc(id).stream()
                .map(TrackingEventResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TrackingEventResponse> historyForCustomer(Long id, Long customerId) {
        Shipment shipment = find(id);
        if (!shipment.getOrder().getCustomer().getId().equals(customerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Shipment not found.");
        }
        return events.findByShipment_IdOrderByEventDateAsc(id).stream()
                .map(TrackingEventResponse::from)
                .toList();
    }

    @Transactional
    public void processTrackerEvent(JsonNode tracker) {
        String trackerId = text(tracker, "id");
        String shipmentId = text(tracker, "shipment_id");
        String trackingCode = text(tracker, "tracking_code");
        Optional<Shipment> match = trackerId == null
                ? Optional.empty()
                : shipments.findByTrackerId(trackerId);
        if (match.isEmpty() && shipmentId != null) {
            match = shipments.findByEasyPostShipmentId(shipmentId);
        }
        if (match.isEmpty() && trackingCode != null) {
            match = shipments.findFirstByTrackingCodeIgnoreCase(trackingCode);
        }
        Shipment shipment = match.orElseThrow(() ->
                new ResourceNotFoundException("No local shipment matches this EasyPost tracker."));
        if (trackerId != null) {
            shipment.setTrackerId(trackerId);
        }
        if (trackingCode != null) {
            shipment.setTrackingCode(trackingCode);
        }
        shipment.setTrackingUrl(orDefault(text(tracker, "public_url"), shipment.getTrackingUrl()));
        applyTracker(shipment, tracker);
        shipments.save(shipment);
    }

    private Shipment find(Long id) {
        return shipments.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found: " + id));
    }

    private void applyTracker(Shipment shipment, JsonNode tracker) {
        JsonNode details = tracker.path("tracking_details");
        Optional<TrackingEvent> previousLatest =
                events.findTopByShipment_IdOrderByEventDateDesc(shipment.getId());
        LocalDateTime previousLatestDate = previousLatest.map(TrackingEvent::getEventDate).orElse(null);
        JsonNode latestIncoming = saveEvents(shipment, details);

        if (!latestIncoming.isMissingNode()) {
            LocalDateTime incomingDate = parseDate(latestIncoming.path("datetime").asText());
            String incomingStatus = orDefault(text(latestIncoming, "status"), shipment.getStatus());
            if (previousLatestDate == null
                    || incomingDate.isAfter(previousLatestDate)
                    || (incomingDate.isEqual(previousLatestDate)
                    && statusRank(incomingStatus) >= statusRank(shipment.getStatus()))) {
                shipment.setStatus(incomingStatus);
            }
        } else {
            String incomingStatus = text(tracker, "status");
            if (incomingStatus != null && statusRank(incomingStatus) >= statusRank(shipment.getStatus())) {
                shipment.setStatus(incomingStatus);
            }
        }
    }

    private JsonNode saveEvents(Shipment shipment, JsonNode details) {
        if (!details.isArray() || details.isEmpty()) {
            return tools.jackson.databind.node.MissingNode.getInstance();
        }
        List<JsonNode> orderedDetails = new ArrayList<>();
        details.forEach(orderedDetails::add);
        orderedDetails.sort(Comparator
                .comparing((JsonNode detail) -> parseDate(detail.path("datetime").asText()))
                .thenComparingInt(detail -> statusRank(text(detail, "status"))));

        JsonNode latest = orderedDetails.get(orderedDetails.size() - 1);
        String eventScope = shipment.getTrackerId() != null
                ? shipment.getTrackerId()
                : shipment.getEasyPostShipmentId();
        for (JsonNode detail : orderedDetails) {
            String date = detail.path("datetime").asText("");
            if (date.isBlank()) {
                throw new IllegalStateException("EasyPost tracking detail is missing its datetime.");
            }
            String status = orDefault(text(detail, "status"), "unknown");
            String eventId = eventScope + ":" + date + ":" + status;
            if (events.existsByEasyPostEventId(eventId)) {
                continue;
            }
            events.save(new TrackingEvent(
                    shipment,
                    eventId,
                    status,
                    text(detail, "status_detail"),
                    text(detail, "message"),
                    parseDate(date)));
        }
        return latest;
    }

    private LocalDateTime parseDate(String value) {
        try {
            return OffsetDateTime.parse(value).toLocalDateTime();
        } catch (java.time.format.DateTimeParseException exception) {
            try {
                return LocalDateTime.parse(value);
            } catch (java.time.format.DateTimeParseException invalidDate) {
                throw new IllegalStateException("EasyPost returned an invalid tracking event datetime.", invalidDate);
            }
        }
    }

    private int statusRank(String status) {
        if (status == null) {
            return -1;
        }
        return switch (status.toLowerCase()) {
            case "unknown" -> 0;
            case "pre_transit" -> 1;
            case "in_transit" -> 2;
            case "available_for_pickup" -> 3;
            case "out_for_delivery" -> 4;
            case "failure", "error", "cancelled", "return_to_sender" -> 5;
            case "delivered" -> 6;
            default -> -1;
        };
    }

    private String text(JsonNode node, String... path) {
        for (String part : path) {
            node = node.path(part);
        }
        return node.isMissingNode() || node.isNull() ? null : node.asText();
    }

    private String orDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
