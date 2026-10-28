package cl.goldenoddjobs.bff.controller;

import cl.goldenoddjobs.bff.model.Notification;
import cl.goldenoddjobs.bff.service.NoticeService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class NotificationController {

    private final NoticeService noticeService;

    public NotificationController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    @GetMapping("/notificaciones")
    public List<Notification> listMine(@AuthenticationPrincipal Jwt jwt) {
        return noticeService.list(jwt.getSubject());
    }
}
