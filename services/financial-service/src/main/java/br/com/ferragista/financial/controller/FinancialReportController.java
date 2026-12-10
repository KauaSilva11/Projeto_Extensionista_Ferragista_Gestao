package br.com.ferragista.financial.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.ferragista.financial.dto.CashFlowResponse;
import br.com.ferragista.financial.dto.ReportResponse;
import br.com.ferragista.financial.service.FinancialReportService;

/** Fluxo de caixa e relatórios (seções 18.5 e 18.6). Acesso restrito ao proprietário (interceptor). */
@RestController
@RequestMapping("/api/v1/financial")
public class FinancialReportController {

	private final FinancialReportService reportService;

	public FinancialReportController(FinancialReportService reportService) {
		this.reportService = reportService;
	}

	@GetMapping("/cash-flow")
	public CashFlowResponse cashFlow(@RequestParam String startDate, @RequestParam String endDate) {
		return reportService.cashFlow(startDate, endDate);
	}

	@GetMapping("/reports")
	public ReportResponse reports(@RequestParam String startDate, @RequestParam String endDate,
			@RequestParam String groupBy) {
		return reportService.report(startDate, endDate, groupBy);
	}
}
