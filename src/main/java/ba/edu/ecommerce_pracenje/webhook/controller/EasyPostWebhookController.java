package ba.edu.ecommerce_pracenje.webhook.controller;

import ba.edu.ecommerce_pracenje.webhook.service.EasyPostWebhookService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/webhooks")
public class EasyPostWebhookController {
    private final EasyPostWebhookService service;

    public EasyPostWebhookController(EasyPostWebhookService service) {
        this.service = service;
    }

    @PostMapping("/easypost")
    @ResponseStatus(HttpStatus.OK)
    public void receive(
            @RequestBody String rawPayload,
            @RequestHeader(name = "X-Hmac-Signature", required = false) String signature) {
        service.receive(rawPayload, signature);
    }
}
