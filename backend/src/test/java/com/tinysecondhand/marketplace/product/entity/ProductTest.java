package com.tinysecondhand.marketplace.product.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ProductTest {
    @Test
    void validatesPriceAndSaleStatusTransitions() {
        assertThatThrownBy(() -> product(0)).isInstanceOf(BusinessException.class);

        Product product = product(50_000);
        product.changeSaleStatus(SaleStatus.RESERVED);
        product.changeSaleStatus(SaleStatus.SOLD);

        assertThat(product.getSaleStatus()).isEqualTo(SaleStatus.SOLD);
        assertThatThrownBy(() -> product.changeSaleStatus(SaleStatus.ON_SALE))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void hiddenProductCanOnlyReturnToSaleOrDelete() {
        Product product = product(50_000);
        product.hide("검토");
        product.changeSaleStatus(SaleStatus.ON_SALE);
        assertThat(product.getSaleStatus()).isEqualTo(SaleStatus.ON_SALE);
    }

    private Product product(long price) {
        return new Product(
                null,
                null,
                "테스트 상품",
                "충분히 긴 테스트 상품 설명입니다.",
                price,
                ProductCondition.GOOD,
                "서울 마포구",
                BigDecimal.valueOf(37.5),
                BigDecimal.valueOf(126.9),
                TradeMethod.BOTH,
                false);
    }
}
