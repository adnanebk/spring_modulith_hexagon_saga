@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {"common::*", "stock::public-api", "coupon::public-api"}
)
package com.example.demo.order;
