package br.com.ferragista.financial.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import br.com.ferragista.financial.entity.ManualRevenue;
import br.com.ferragista.financial.entity.Revenue;
import br.com.ferragista.financial.entity.RevenueOrigin;

/** Receita na API pública (seção 18.3), manual ou originada por venda. */
public record RevenueView(UUID revenueId, RevenueOrigin origem, UUID saleId, String descricao, BigDecimal valor,
		LocalDate data, OffsetDateTime createdAt) {

	/** Fuso usado para obter a data de calendário das receitas originadas por venda (seção 18.3). */
	public static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Sao_Paulo");

	public static RevenueView from(ManualRevenue revenue) {
		return new RevenueView(revenue.getId(), RevenueOrigin.MANUAL, null, revenue.getDescription(),
				revenue.getAmount().setScale(2), revenue.getRevenueDate(),
				revenue.getCreatedAt().atOffset(ZoneOffset.UTC));
	}

	public static RevenueView from(Revenue revenue) {
		return new RevenueView(revenue.getSaleId(), RevenueOrigin.VENDA, revenue.getSaleId(), null,
				revenue.getTotalAmount().setScale(2), saleRevenueDate(revenue),
				revenue.getCreatedAt().atOffset(ZoneOffset.UTC));
	}

	/** Data de calendário do instante de criação convertido para {@code America/Sao_Paulo}. */
	public static LocalDate saleRevenueDate(Revenue revenue) {
		return revenue.getCreatedAt().atZone(BUSINESS_ZONE).toLocalDate();
	}
}
