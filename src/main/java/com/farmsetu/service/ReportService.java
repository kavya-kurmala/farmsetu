package com.farmsetu.service;

import com.farmsetu.dto.CommonDtos.ContactRequest;
import com.farmsetu.dto.CommonDtos.ReportRequest;
import com.farmsetu.entity.ContactMessage;
import com.farmsetu.entity.Report;
import com.farmsetu.entity.enums.ReportTargetType;
import com.farmsetu.exception.ApiException;
import com.farmsetu.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creation side of reports and contact messages (the admin side lives in AdminService). */
@Service
public class ReportService {

    private final ReportRepository reports;
    private final ProductRepository products;
    private final UserRepository users;
    private final ReviewRepository reviews;
    private final ContactMessageRepository contacts;

    public ReportService(ReportRepository reports, ProductRepository products, UserRepository users,
                         ReviewRepository reviews, ContactMessageRepository contacts) {
        this.reports = reports;
        this.products = products;
        this.users = users;
        this.reviews = reviews;
        this.contacts = contacts;
    }

    @Transactional
    public void report(Long reporterId, ReportRequest req) {
        boolean exists = switch (req.targetType()) {
            case PRODUCT -> products.existsById(req.targetId());
            case USER -> users.existsById(req.targetId());
            case REVIEW -> reviews.existsById(req.targetId());
        };
        if (!exists) {
            throw ApiException.notFound("The item you are reporting no longer exists.");
        }
        if (req.targetType() == ReportTargetType.USER && req.targetId().equals(reporterId)) {
            throw ApiException.badRequest("You cannot report yourself.");
        }
        Report r = new Report();
        r.setReporter(users.getReferenceById(reporterId));
        r.setTargetType(req.targetType());
        r.setTargetId(req.targetId());
        r.setReason(req.reason().trim());
        reports.save(r);
    }

    @Transactional
    public void contact(ContactRequest req) {
        ContactMessage m = new ContactMessage();
        m.setName(req.name().trim());
        m.setEmail(req.email().trim());
        m.setMessage(req.message().trim());
        contacts.save(m);
    }
}
