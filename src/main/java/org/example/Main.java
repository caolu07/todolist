package org.example;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Callback;
import javafx.util.Duration;

import org.example.model.Category;
import org.example.model.Task;
import org.example.ui.TaskCell;
import org.example.ui.TaskSection;

public class Main extends Application {

    private enum Filter {
        ALL, ACTIVE, COMPLETED
    }

    private final Map<Category, ObservableList<Task>> tasksByCategory = new EnumMap<>(Category.class);
    private final Map<Category, TaskSection> sections = new EnumMap<>(Category.class);

    private final TextField titleField = new TextField();
    private final ComboBox<Category> categoryBox = new ComboBox<>();
    private final Label statsLabel = new Label();
    private final ToggleGroup filterGroup = new ToggleGroup();
    private final PauseTransition errorFlash = new PauseTransition(Duration.seconds(1.2));

    private Filter currentFilter = Filter.ALL;

    @Override
    public void start(Stage stage) {
        for (Category category : Category.values()) {
            tasksByCategory.put(category, FXCollections.observableArrayList());
        }

        BorderPane root = new BorderPane();
        root.getStyleClass().add("app-root");
        root.setTop(buildTopArea());
        root.setCenter(buildBoard());
        root.setBottom(buildFooter());

        Scene scene = new Scene(root, 900, 680);
        scene.getStylesheets().add(Objects.requireNonNull(
                getClass().getResource("/styles.css")).toExternalForm());

        stage.setTitle("TodoList · 我的待办事项");
        stage.setMinWidth(760);
        stage.setMinHeight(560);
        stage.setScene(scene);
        stage.show();

        recalcStats();
        titleField.requestFocus();
    }

    private VBox buildTopArea() {
        Label appTitle = new Label("TodoList · 我的待办事项");
        appTitle.getStyleClass().add("app-title");

        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        Label dateLabel = new Label("今天 · " + today);
        dateLabel.getStyleClass().add("date-label");

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);

        HBox header = new HBox(appTitle, headerSpacer, dateLabel);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("header");

        titleField.setPromptText("输入新的待办事项…");
        titleField.setMaxWidth(Double.MAX_VALUE);
        titleField.getStyleClass().add("title-input");
        HBox.setHgrow(titleField, Priority.ALWAYS);
        titleField.setOnAction(event -> addTask());
        titleField.textProperty().addListener((obs, oldText, newText) ->
                titleField.getStyleClass().remove("input-error"));

        Label categoryLabel = new Label("分类");
        categoryLabel.getStyleClass().add("field-label");

        categoryBox.getItems().setAll(Category.values());
        categoryBox.getSelectionModel().select(Category.URGENT_IMPORTANT);
        categoryBox.getStyleClass().add("category-select");
        categoryBox.setPrefWidth(180);
        categoryBox.setCellFactory(list -> createCategoryCell());
        categoryBox.setButtonCell(createCategoryCell());

        Button addButton = new Button("＋ 添加");
        addButton.getStyleClass().add("add-button");
        addButton.setOnAction(event -> addTask());

        HBox inputBar = new HBox(10, titleField, categoryLabel, categoryBox, addButton);
        inputBar.setAlignment(Pos.CENTER_LEFT);
        inputBar.getStyleClass().add("input-bar");

        VBox top = new VBox(header, inputBar);
        top.getStyleClass().add("top-area");
        return top;
    }

    private ScrollPane buildBoard() {
        VBox sectionsBox = new VBox();
        sectionsBox.getStyleClass().add("sections");

        Callback<ListView<Task>, ListCell<Task>> cellFactory =
                view -> new TaskCell(this::deleteTask, this::moveTask);

        for (Category category : Category.values()) {
            TaskSection section = new TaskSection(category, tasksByCategory.get(category), cellFactory);
            sections.put(category, section);
            sectionsBox.getChildren().add(section);
        }

        ScrollPane scrollPane = new ScrollPane(sectionsBox);
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.getStyleClass().add("board-scroll");
        return scrollPane;
    }

    private HBox buildFooter() {
        statsLabel.getStyleClass().add("stats-label");

        ToggleButton allButton = createFilterButton("全部", Filter.ALL, true);
        ToggleButton activeButton = createFilterButton("未完成", Filter.ACTIVE, false);
        ToggleButton completedButton = createFilterButton("已完成", Filter.COMPLETED, false);

        filterGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle == null) {
                // 避免再次点击已选中的筛选按钮后没有任何选中项
                if (oldToggle != null) {
                    oldToggle.setSelected(true);
                }
                return;
            }
            currentFilter = (Filter) newToggle.getUserData();
            applyStatusPredicate();
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox footer = new HBox(statsLabel, spacer, allButton, activeButton, completedButton);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.getStyleClass().add("footer");
        return footer;
    }

    private ToggleButton createFilterButton(String text, Filter filter, boolean selected) {
        ToggleButton button = new ToggleButton(text);
        button.setUserData(filter);
        button.setToggleGroup(filterGroup);
        button.setSelected(selected);
        button.setFocusTraversable(false);
        button.getStyleClass().add("filter-button");
        return button;
    }

    private ListCell<Category> createCategoryCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Category category, boolean empty) {
                super.updateItem(category, empty);
                if (empty || category == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }

                Label dot = new Label("●");
                dot.setStyle("-fx-text-fill: " + category.getColor() + ";");
                Label name = new Label(category.getDisplayName());

                HBox box = new HBox(6, dot, name);
                box.setAlignment(Pos.CENTER_LEFT);
                setGraphic(box);
                setText(null);
            }
        };
    }

    private void addTask() {
        String title = titleField.getText() == null ? "" : titleField.getText().trim();
        if (title.isEmpty()) {
            flashInputError();
            return;
        }

        Category category = categoryBox.getValue() == null
                ? Category.URGENT_IMPORTANT
                : categoryBox.getValue();

        Task task = new Task(title, category);
        task.doneProperty().addListener((obs, oldValue, newValue) -> {
            recalcStats();
            if (currentFilter != Filter.ALL) {
                applyStatusPredicate();
            }
        });

        tasksByCategory.get(category).add(task);

        titleField.clear();
        titleField.requestFocus();
        selectFilter(Filter.ALL);
        recalcStats();
    }

    private void flashInputError() {
        if (!titleField.getStyleClass().contains("input-error")) {
            titleField.getStyleClass().add("input-error");
        }
        titleField.requestFocus();
        errorFlash.stop();
        errorFlash.setOnFinished(event -> titleField.getStyleClass().remove("input-error"));
        errorFlash.playFromStart();
    }

    private void deleteTask(Task task) {
        ObservableList<Task> tasks = tasksByCategory.get(task.getCategory());
        if (tasks != null) {
            tasks.remove(task);
        }
        recalcStats();
    }

    private void moveTask(Task task, Category newCategory) {
        Category oldCategory = task.getCategory();
        if (oldCategory == newCategory) {
            return;
        }

        tasksByCategory.get(oldCategory).remove(task);
        task.setCategory(newCategory);
        tasksByCategory.get(newCategory).add(task);
        recalcStats();
    }

    private void selectFilter(Filter filter) {
        for (Toggle toggle : filterGroup.getToggles()) {
            if (toggle.getUserData() == filter) {
                toggle.setSelected(true);
                return;
            }
        }
    }

    private void applyStatusPredicate() {
        Predicate<Task> predicate = predicateFor(currentFilter);
        for (TaskSection section : sections.values()) {
            section.setStatusPredicate(predicate);
        }
    }

    private Predicate<Task> predicateFor(Filter filter) {
        return switch (filter) {
            case ALL -> task -> true;
            case ACTIVE -> task -> !task.isDone();
            case COMPLETED -> Task::isDone;
        };
    }

    private void recalcStats() {
        int total = 0;
        int completed = 0;

        for (ObservableList<Task> tasks : tasksByCategory.values()) {
            total += tasks.size();
            for (Task task : tasks) {
                if (task.isDone()) {
                    completed++;
                }
            }
        }

        int remaining = total - completed;
        statsLabel.setText("共 " + total + " 项 · 未完成 " + remaining + " · 已完成 " + completed);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
