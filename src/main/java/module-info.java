module com.dkostin.dendy {
    requires static lombok;

    requires java.desktop;
    requires java.xml;
    requires java.naming;
    requires java.management;

    requires javafx.controls;
    requires javafx.graphics;
    requires javafx.fxml;

    requires org.slf4j;

    exports com.dkostin.dendy;
    exports com.dkostin.dendy.audio;
    exports com.dkostin.dendy.controller;
    exports com.dkostin.dendy.engine;
    exports com.dkostin.dendy.map;
    exports com.dkostin.dendy.model;
    exports com.dkostin.dendy.render;
    exports com.dkostin.dendy.util;

    opens com.dkostin.dendy to javafx.graphics, javafx.fxml;
    opens com.dkostin.dendy.controller to javafx.fxml;
}
