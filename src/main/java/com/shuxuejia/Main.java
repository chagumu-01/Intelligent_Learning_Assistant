package com.shuxuejia;

import com.shuxuejia.server.AppServer;

public class Main {
    public static void main(String[] args) throws Exception {
        new AppServer(8080).start();
    }
}
