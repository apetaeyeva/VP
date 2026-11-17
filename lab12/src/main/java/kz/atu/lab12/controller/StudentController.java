package kz.atu.lab12.controller;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import kz.atu.lab12.model.Student;
import kz.atu.lab12.repository.StudentRepository;

import java.sql.SQLException;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StudentController {

    private static final Logger LOG = Logger.getLogger(StudentController.class.getName());

    @FXML private TableView<Student> tableStudents;
    @FXML private TableColumn<Student, Number> colId;
    @FXML private TableColumn<Student, String> colName, colGroup;
    @FXML private TableColumn<Student, Number> colGpa;
    @FXML private TextField txtName, txtGroup, txtGpa, txtSearch;
    @FXML private Label lblStatus;

    private final StudentRepository repository = new StudentRepository();
    private final ObservableList<Student> items = FXCollections.observableArrayList();
    private final FilteredList<Student> filtered = new FilteredList<>(items, s -> true);

    @FXML
    private void initialize() {
        colId.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().id()));
        colName.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().fullName()));
        colGroup.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().groupName()));
        colGpa.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().gpa()));

        // FilteredList -> SortedList: поиск + сортировка по клику на заголовок (в т.ч. по GPA)
        SortedList<Student> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(tableStudents.comparatorProperty());
        tableStudents.setItems(sorted);

        txtSearch.textProperty().addListener((obs, oldV, newV) -> {
            String q = newV == null ? "" : newV.trim().toLowerCase();
            filtered.setPredicate(s -> s.fullName().toLowerCase().contains(q)
                    || s.groupName().toLowerCase().contains(q));
            updateStatus();
        });

        // Выбор строки заполняет поля ввода
        tableStudents.getSelectionModel().selectedItemProperty().addListener((obs, oldV, s) -> {
            if (s != null) {
                txtName.setText(s.fullName());
                txtGroup.setText(s.groupName());
                txtGpa.setText(String.valueOf(s.gpa()));
            }
        });

        try {
            repository.initializeDatabase();
            refresh();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Ошибка инициализации БД", e);
            showError("Не удалось открыть базу данных");
        }
    }

    private void refresh() throws SQLException {
        items.setAll(repository.findAll());
        updateStatus();
    }

    private void updateStatus() {
        lblStatus.setText("Записей: " + filtered.size() + " из " + items.size());
    }

    /** Проверяет поля ввода и возвращает GPA; при ошибке бросает IllegalArgumentException. */
    private double readGpa() {
        String name = txtName.getText() == null ? "" : txtName.getText().trim();
        String group = txtGroup.getText() == null ? "" : txtGroup.getText().trim();
        if (name.isBlank() || group.isBlank()) {
            throw new IllegalArgumentException("Заполните ФИО и группу");
        }
        double gpa;
        try {
            gpa = Double.parseDouble(txtGpa.getText().trim().replace(',', '.'));
        } catch (NumberFormatException | NullPointerException e) {
            throw new IllegalArgumentException("GPA должен быть числом");
        }
        if (!Double.isFinite(gpa) || gpa < 0 || gpa > 4) {
            throw new IllegalArgumentException("GPA должен быть от 0 до 4");
        }
        return gpa;
    }

    @FXML
    private void onAdd() {
        try {
            double gpa = readGpa();
            repository.insert(txtName.getText().trim(), txtGroup.getText().trim(), gpa);
            refresh();
            onClear();
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Ошибка INSERT", e);
            showError("Ошибка сохранения в БД");
        }
    }

    @FXML
    private void onUpdate() {
        Student selected = tableStudents.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Выберите запись в таблице");
            return;
        }
        try {
            double gpa = readGpa();
            int rows = repository.update(selected.id(), txtName.getText().trim(),
                    txtGroup.getText().trim(), gpa);
            if (rows == 0) {
                showError("Запись не найдена (возможно, уже удалена)");
            }
            refresh();
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Ошибка UPDATE", e);
            showError("Ошибка изменения записи");
        }
    }

    @FXML
    private void onDelete() {
        Student selected = tableStudents.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Выберите запись в таблице");
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Удалить студента «" + selected.fullName() + "»?",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText("Подтверждение удаления");
        Optional<ButtonType> answer = confirm.showAndWait();
        if (answer.isEmpty() || answer.get() != ButtonType.OK) {
            return; // отмена: данные остаются
        }
        try {
            repository.delete(selected.id());
            refresh();
            onClear();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Ошибка DELETE", e);
            showError("Ошибка удаления записи");
        }
    }

    @FXML
    private void onRefresh() {
        try {
            refresh();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Ошибка SELECT", e);
            showError("Не удалось прочитать данные из БД");
        }
    }

    @FXML
    private void onClear() {
        txtName.clear();
        txtGroup.clear();
        txtGpa.clear();
        tableStudents.getSelectionModel().clearSelection();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setHeaderText("Ошибка");
        alert.showAndWait();
    }
}
