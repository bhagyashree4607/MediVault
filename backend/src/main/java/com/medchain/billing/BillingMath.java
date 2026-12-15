package com.medchain.billing;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class BillingMath {
    private BillingMath(){}
    public record Amounts(BigDecimal subtotal,BigDecimal discount,BigDecimal tax,BigDecimal total){}
    public static BigDecimal money(BigDecimal value){return value.setScale(2,RoundingMode.HALF_UP);}
    public static Amounts calculate(BigDecimal price,int quantity,BigDecimal discountRate,BigDecimal taxRate){
        var subtotal=money(price.multiply(BigDecimal.valueOf(quantity)));
        var discount=money(subtotal.multiply(discountRate).movePointLeft(2));
        var net=subtotal.subtract(discount);
        var tax=money(net.multiply(taxRate).movePointLeft(2));
        return new Amounts(subtotal,discount,tax,net.add(tax));
    }
}
