package com.commandflow.vm;

import java.io.IOException;

public interface EmailService {
    void send(String to, String message) throws IOException;
}
