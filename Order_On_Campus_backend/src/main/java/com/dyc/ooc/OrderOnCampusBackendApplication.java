package com.dyc.ooc;

import com.dyc.ooc.service.impl.AdminInitializer;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.annotation.EnableScheduling;



@SpringBootApplication
@EnableScheduling
public class OrderOnCampusBackendApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(OrderOnCampusBackendApplication.class, args);
        AdminInitializer adminInitializer = context.getBean(AdminInitializer.class);
        adminInitializer.adminInit();
        adminInitializer.canteenAdminInit();
        System.out.println("系统启动成功！");
    }

}
