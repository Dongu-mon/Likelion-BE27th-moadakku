package com.moadakku.report.controller;


import com.moadakku.common.security.UserPrincipal;
import com.moadakku.report.enums.ReportReasonType;
import com.moadakku.report.enums.ReportTargetType;
import com.moadakku.report.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportPageController {

    private final ReportService reportService;

    // SCR-REPORT-001 신고 접수
    @GetMapping("/new")
    public String reportForm(@RequestParam ReportTargetType targetType,
                             @RequestParam Integer targetId,
                             @AuthenticationPrincipal UserPrincipal user,
                             Model model) {
        model.addAttribute("target", reportService.getTarget(targetType, targetId, user.getUserId()));
        model.addAttribute("reasons", ReportReasonType.values());
        return "report/new";
    }
}
