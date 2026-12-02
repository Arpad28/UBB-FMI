module socialnetwork {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;

    opens gui to javafx.fxml;
    opens Domain to javafx.base;

    exports gui;
    exports Domain;
    exports Domain.validators;
    exports Repository;
    exports Service;
    exports util.paging;
    exports utils.observer;
}