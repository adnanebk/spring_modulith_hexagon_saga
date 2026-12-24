@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {"common::data", "common::events", "common::exceptions", "stock::public-api", "coupon::public-api"}
)
package com.example.demo.order;
