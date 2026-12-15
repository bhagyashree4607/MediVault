package com.medchain.billing;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class BillingMathTest {
    @Test void roundsTaxAfterDiscount(){
        var result=BillingMath.calculate(new BigDecimal("10.99"),3,new BigDecimal("5"),new BigDecimal("12"));
        assertEquals(new BigDecimal("32.97"),result.subtotal());
        assertEquals(new BigDecimal("1.65"),result.discount());
        assertEquals(new BigDecimal("3.76"),result.tax());
        assertEquals(new BigDecimal("35.08"),result.total());
    }
    @Test void fullDiscount(){
        assertEquals(new BigDecimal("0.00"),BillingMath.calculate(BigDecimal.TEN,1,new BigDecimal("100"),BigDecimal.TEN).total());
    }
}
