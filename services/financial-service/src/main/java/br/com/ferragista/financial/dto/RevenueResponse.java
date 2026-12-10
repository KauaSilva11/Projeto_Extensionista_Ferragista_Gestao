package br.com.ferragista.financial.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import br.com.ferragista.financial.entity.Revenue;

public record RevenueResponse(UUID saleId, BigDecimal valorTotal, OffsetDateTime createdAt) {

	public static RevenueResponse from(Revenue revenue) {
		return new RevenueResponse(revenue.getSaleId(), revenue.getTotalAmount().setScale(2),
				revenue.getCreatedAt().atOffset(ZoneOffset.UTC));
	}
}
