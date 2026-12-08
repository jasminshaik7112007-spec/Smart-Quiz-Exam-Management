
import javafx.application.Application;
import javafx.collections.*;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.*;

public class SmartExamQuizApp extends Application {

    private static final String STUDENTS = "students.csv";
    private static final String QUESTIONS = "questions.csv";
    private static final String EXAMS = "exams.csv";
    private static final String RESULTS = "results.csv";

    private final ObservableList<Question> questionList =
            FXCollections.observableArrayList();

    private final ObservableList<Exam> examList =
            FXCollections.observableArrayList();

    private final ObservableList<Result> resultList =
            FXCollections.observableArrayList();

    private Stage stage;
    private String currentStudent = "";

    // ---------------- MODEL CLASSES ----------------

    static class Question {
        String id, subject, question;
        String a, b, c, d, answer;

        Question(String id, String subject, String question,
                 String a, String b, String c, String d, String answer) {
            this.id = id;
            this.subject = subject;
            this.question = question;
            this.a = a;
            this.b = b;
            this.c = c;
            this.d = d;
            this.answer = answer;
        }

        String toCSV() {
            return encode(id) + "," + encode(subject) + "," +
                    encode(question) + "," + encode(a) + "," +
                    encode(b) + "," + encode(c) + "," +
                    encode(d) + "," + encode(answer);
        }

        static Question fromCSV(String line) {
            String[] p = line.split(",", -1);
            return new Question(decode(p[0]), decode(p[1]),
                    decode(p[2]), decode(p[3]), decode(p[4]),
                    decode(p[5]), decode(p[6]), decode(p[7]));
        }
    }

    static class Exam {
        String id, title, subject;
        int duration;
        boolean active;

        Exam(String id, String title, String subject,
             int duration, boolean active) {
            this.id = id;
            this.title = title;
            this.subject = subject;
            this.duration = duration;
            this.active = active;
        }

        public String getTitle() { return title; }
        public String getSubject() { return subject; }
        public int getDuration() { return duration; }
        public String getStatus() { return active ? "Active" : "Inactive"; }

        String toCSV() {
            return encode(id) + "," + encode(title) + "," +
                    encode(subject) + "," + duration + "," + active;
        }

        static Exam fromCSV(String line) {
            String[] p = line.split(",", -1);
            return new Exam(decode(p[0]), decode(p[1]),
                    decode(p[2]), Integer.parseInt(p[3]),
                    Boolean.parseBoolean(p[4]));
        }

        @Override
        public String toString() {
            return title + " - " + subject +
                    (active ? " (Available)" : " (Inactive)");
        }
    }

    static class Result {
        String student, exam, date;
        int score, total;

        Result(String student, String exam, int score,
               int total, String date) {
            this.student = student;
            this.exam = exam;
            this.score = score;
            this.total = total;
            this.date = date;
        }

        public String getStudent() { return student; }
        public String getExam() { return exam; }
        public int getScore() { return score; }
        public int getTotal() { return total; }
        public String getDate() { return date; }

        String toCSV() {
            return encode(student) + "," + encode(exam) + "," +
                    score + "," + total + "," + encode(date);
        }

        static Result fromCSV(String line) {
            String[] p = line.split(",", -1);
            return new Result(decode(p[0]), decode(p[1]),
                    Integer.parseInt(p[2]), Integer.parseInt(p[3]),
                    decode(p[4]));
        }
    }

    // ---------------- FILE HANDLING ----------------

    private static String encode(String value) {
        return Base64.getUrlEncoder().encodeToString(
                value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String decode(String value) {
        return new String(Base64.getUrlDecoder().decode(value),
                java.nio.charset.StandardCharsets.UTF_8);
    }

    private void appendFile(String file, String data) {
        try (BufferedWriter writer = Files.newBufferedWriter(
                Paths.get(file),
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND)) {
            writer.write(data);
            writer.newLine();
        } catch (IOException e) {
            showAlert("File Error", "Unable to save data: " + e.getMessage());
        }
    }

    private List<String> readFile(String file) {
        try {
            Path path = Paths.get(file);
            if (!Files.exists(path)) return new ArrayList<>();
            return Files.readAllLines(path);
        } catch (IOException e) {
            showAlert("File Error", "Unable to read data: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    private void loadData() {
        questionList.clear();
        examList.clear();
        resultList.clear();

        for (String line : readFile(QUESTIONS)) {
            if (!line.isBlank()) {
                try {
                    questionList.add(Question.fromCSV(line));
                } catch (RuntimeException e) {
                    System.err.println("Skipping invalid question record.");
                }
            }
        }

        for (String line : readFile(EXAMS)) {
            if (!line.isBlank()) {
                try {
                    examList.add(Exam.fromCSV(line));
                } catch (RuntimeException e) {
                    System.err.println("Skipping invalid exam record.");
                }
            }
        }

        for (String line : readFile(RESULTS)) {
            if (!line.isBlank()) {
                try {
                    resultList.add(Result.fromCSV(line));
                } catch (RuntimeException e) {
                    System.err.println("Skipping invalid result record.");
                }
            }
        }
    }

    // ---------------- COMMON METHODS ----------------

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private boolean validText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(password.getBytes(
                    java.nio.charset.StandardCharsets.UTF_8));

            StringBuilder result = new StringBuilder();
            for (byte b : bytes) {
                result.append(String.format("%02x", b));
            }
            return result.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private boolean studentExists(String username) {
        for (String line : readFile(STUDENTS)) {
            String[] p = line.split(",", -1);
            if (p.length == 3 && decode(p[1]).equalsIgnoreCase(username)) {
                return true;
            }
        }
        return false;
    }

    private boolean studentLogin(String username, String password) {
        for (String line : readFile(STUDENTS)) {
            String[] p = line.split(",", -1);
            if (p.length == 3 &&
                    decode(p[1]).equalsIgnoreCase(username) &&
                    decode(p[2]).equals(hashPassword(password))) {
                return true;
            }
        }
        return false;
    }

    private boolean alreadyAttempted(String examId) {
        for (Result r : resultList) {
            if (r.student.equals(currentStudent) &&
                    r.exam.equals(examId)) {
                return true;
            }
        }
        return false;
    }

    // ---------------- APPLICATION START ----------------

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        loadData();
        showLogin();
    }

    // ---------------- LOGIN SCREEN ----------------

    private void showLogin() {
        Label heading = new Label("SMART EXAMINATION & QUIZ MANAGEMENT SYSTEM");
        heading.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");

        TextField username = new TextField();
        username.setPromptText("Username");

        PasswordField password = new PasswordField();
        password.setPromptText("Password");

        Button adminButton = new Button("Admin Login");
        Button studentButton = new Button("Student Login");
        Button registerButton = new Button("Student Registration");

        adminButton.setOnAction(e -> {
            if (username.getText().equals("admin") &&
                    password.getText().equals("admin123")) {
                showAdminDashboard();
            } else {
                showAlert("Login Failed", "Invalid administrator credentials.");
            }
        });

        studentButton.setOnAction(e -> {
            String user = username.getText().trim();
            if (studentLogin(user, password.getText())) {
                currentStudent = user;
                showStudentDashboard();
            } else {
                showAlert("Login Failed", "Invalid student username or password.");
            }
        });

        registerButton.setOnAction(e -> showRegistration());

        VBox root = new VBox(12, heading, username, password,
                adminButton, studentButton, registerButton);
        root.setPadding(new Insets(25));
        root.setMaxWidth(450);

        showScene(root, 650, 450, "Smart Examination & Quiz Management System");
    }

    // ---------------- STUDENT REGISTRATION ----------------

    private void showRegistration() {
        TextField name = new TextField();
        name.setPromptText("Full Name");

        TextField username = new TextField();
        username.setPromptText("Choose Username");

        PasswordField password = new PasswordField();
        password.setPromptText("Choose Password");

        Button register = new Button("Register");
        Button back = new Button("Back");

        register.setOnAction(e -> {
            String n = name.getText().trim();
            String u = username.getText().trim();
            String p = password.getText();

            if (!validText(n) || !validText(u) || p.length() < 4) {
                showAlert("Invalid Details",
                        "Enter all details. Password must contain at least 4 characters.");
                return;
            }

            if (studentExists(u)) {
                showAlert("Registration Failed", "Username already exists.");
                return;
            }

            String id = "STU" + System.currentTimeMillis();
            String record = encode(id) + "," + encode(u) + "," +
                    encode(hashPassword(p));

            appendFile(STUDENTS, record);
            showAlert("Success", "Student registered successfully.");
            showLogin();
        });

        back.setOnAction(e -> showLogin());

        VBox root = new VBox(12,
                new Label("STUDENT REGISTRATION"),
                name, username, password, register, back);
        root.setPadding(new Insets(25));

        showScene(root, 500, 400, "Student Registration");
    }

    // ---------------- ADMIN DASHBOARD ----------------

    private void showAdminDashboard() {
        Label heading = new Label("ADMIN DASHBOARD");
        heading.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");

        Button questions = new Button("Question Management");
        Button exams = new Button("Exam Management");
        Button results = new Button("View Results");
        Button logout = new Button("Logout");

        questions.setOnAction(e -> showQuestionManagement());
        exams.setOnAction(e -> showExamManagement());
        results.setOnAction(e -> showAdminResults());
        logout.setOnAction(e -> showLogin());

        VBox root = new VBox(18, heading, questions, exams, results, logout);
        root.setPadding(new Insets(25));

        showScene(root, 650, 450, "Admin Dashboard");
    }

    // ---------------- QUESTION MANAGEMENT ----------------

    private void showQuestionManagement() {
        TextField subject = new TextField();
        subject.setPromptText("Subject");

        TextField question = new TextField();
        question.setPromptText("Enter Question");

        TextField a = new TextField();
        a.setPromptText("Option A");

        TextField b = new TextField();
        b.setPromptText("Option B");

        TextField c = new TextField();
        c.setPromptText("Option C");

        TextField d = new TextField();
        d.setPromptText("Option D");

        ComboBox<String> answer = new ComboBox<>(
                FXCollections.observableArrayList("A", "B", "C", "D"));
        answer.setPromptText("Correct Answer");

        TableView<Question> table = new TableView<>();
        FilteredList<Question> filtered =
                new FilteredList<>(questionList, q -> true);
        table.setItems(filtered);

        TableColumn<Question, String> subjectCol =
                new TableColumn<>("Subject");

        subjectCol.setCellValueFactory(
                cellData -> new javafx.beans.property.ReadOnlyStringWrapper(
                        cellData.getValue().subject));

        TableColumn<Question, String> questionCol =
                new TableColumn<>("Question");

        questionCol.setCellValueFactory(
                cellData -> new javafx.beans.property.ReadOnlyStringWrapper(
                        cellData.getValue().question));

        table.getColumns().addAll(subjectCol, questionCol);

        ComboBox<String> filter = new ComboBox<>();
        filter.getItems().add("All");
        questionList.forEach(q -> {
            if (!filter.getItems().contains(q.subject)) {
                filter.getItems().add(q.subject);
            }
        });
        filter.setValue("All");
        filtered.setPredicate(q -> true);

        filter.setOnAction(e -> {
            String selected = filter.getValue();
            filtered.setPredicate(q ->
                    selected.equals("All") || q.subject.equalsIgnoreCase(selected));
        });

        Button add = new Button("Add Question");
        Button delete = new Button("Delete Selected");
        Button back = new Button("Back");

        add.setOnAction(e -> {
            if (!validText(subject.getText()) ||
                    !validText(question.getText()) ||
                    !validText(a.getText()) ||
                    !validText(b.getText()) ||
                    !validText(c.getText()) ||
                    !validText(d.getText()) ||
                    answer.getValue() == null) {
                showAlert("Validation Error", "Please complete all question fields.");
                return;
            }

            Question q = new Question(
                    "Q" + System.currentTimeMillis(),
                    subject.getText().trim(),
                    question.getText().trim(),
                    a.getText().trim(), b.getText().trim(),
                    c.getText().trim(), d.getText().trim(),
                    answer.getValue());

            questionList.add(q);
            appendFile(QUESTIONS, q.toCSV());

            filter.getItems().clear();
            filter.getItems().add("All");
            questionList.forEach(item -> {
                if (!filter.getItems().contains(item.subject)) {
                    filter.getItems().add(item.subject);
                }
            });

            showAlert("Success", "Question added successfully.");
            subject.clear();
            question.clear();
            a.clear();
            b.clear();
            c.clear();
            d.clear();
            answer.setValue(null);
        });

        delete.setOnAction(e -> {
            Question selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showAlert("Selection Required", "Select a question to delete.");
                return;
            }

            questionList.remove(selected);
            saveQuestions();
            table.refresh();
        });

        back.setOnAction(e -> showAdminDashboard());

        VBox root = new VBox(10,
                new Label("QUESTION MANAGEMENT"),
                subject, question, a, b, c, d, answer, add,
                new Label("Question List"), filter, table, delete, back);
        root.setPadding(new Insets(15));

        showScene(root, 850, 750, "Question Management");
    }

    private void saveQuestions() {
        try (BufferedWriter writer = Files.newBufferedWriter(
                Paths.get(QUESTIONS))) {
            for (Question q : questionList) {
                writer.write(q.toCSV());
                writer.newLine();
            }
        } catch (IOException e) {
            showAlert("File Error", "Unable to update questions.csv");
        }
    }

    // ---------------- EXAM MANAGEMENT ----------------

    private void showExamManagement() {
        TextField title = new TextField();
        title.setPromptText("Exam Title");

        TextField subject = new TextField();
        subject.setPromptText("Subject (use the same subject as your questions)");

        TextField duration = new TextField();
        duration.setPromptText("Duration in minutes");

        // Bind the table directly to the observable examList.
        TableView<Exam> table = new TableView<>();
        table.setItems(examList);
        table.setPlaceholder(new Label("No examinations created yet."));
        table.setPrefHeight(320);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<Exam, String> titleCol = new TableColumn<>("Exam");
        titleCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyStringWrapper(
                        cell.getValue().title));

        TableColumn<Exam, String> subjectCol = new TableColumn<>("Subject");
        subjectCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyStringWrapper(
                        cell.getValue().subject));

        TableColumn<Exam, Number> durationCol = new TableColumn<>("Duration (min)");
        durationCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyIntegerWrapper(
                        cell.getValue().duration));

        TableColumn<Exam, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyStringWrapper(
                        cell.getValue().active ? "Active" : "Inactive"));

        table.getColumns().setAll(titleCol, subjectCol, durationCol, statusCol);

        Button create = new Button("Create Exam");
        Button toggle = new Button("Activate / Deactivate");
        Button back = new Button("Back");

        create.setOnAction(e -> {
            String examTitle = title.getText().trim();
            String examSubject = subject.getText().trim();

            if (!validText(examTitle) || !validText(examSubject)) {
                showAlert("Validation Error", "Enter exam title and subject.");
                return;
            }

            int minutes;
            try {
                minutes = Integer.parseInt(duration.getText().trim());
                if (minutes <= 0) throw new NumberFormatException();
            } catch (NumberFormatException ex) {
                showAlert("Invalid Duration", "Enter a positive whole number for duration.");
                return;
            }

            // Exam creation is allowed even before questions are entered.
            // A student will be warned if no matching questions exist when starting it.
            Exam exam = new Exam("EX" + System.currentTimeMillis(),
                    examTitle, examSubject, minutes, false);

            examList.add(exam);
            table.refresh();
            table.scrollTo(exam);

            appendFile(EXAMS, exam.toCSV());

            title.clear();
            subject.clear();
            duration.clear();
            showAlert("Success", "Exam created successfully. Select it and activate it when ready.");
        });

        toggle.setOnAction(e -> {
            Exam selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showAlert("Selection Required", "Select an examination from the table first.");
                return;
            }

            selected.active = !selected.active;
            saveExams();
            table.refresh();
            showAlert("Exam Status", selected.title + " is now " +
                    (selected.active ? "Active" : "Inactive") + ".");
        });

        back.setOnAction(e -> showAdminDashboard());

        VBox root = new VBox(10,
                new Label("EXAM MANAGEMENT"),
                title, subject, duration, create, table, toggle, back);
        root.setPadding(new Insets(15));
        VBox.setVgrow(table, Priority.ALWAYS);

        showScene(root, 850, 650, "Exam Management");
    }

    private void saveExams() {
        try (BufferedWriter writer = Files.newBufferedWriter(Paths.get(EXAMS))) {
            for (Exam exam : examList) {
                writer.write(exam.toCSV());
                writer.newLine();
            }
        } catch (IOException e) {
            showAlert("File Error", "Unable to update exams.csv");
        }
    }

    // ---------------- STUDENT DASHBOARD ----------------

    private void showStudentDashboard() {
        Label heading = new Label("WELCOME, " + currentStudent);
        heading.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");

        Button available = new Button("Available Examinations");
        Button results = new Button("My Results");
        Button logout = new Button("Logout");

        available.setOnAction(e -> showAvailableExams());
        results.setOnAction(e -> showStudentResults());
        logout.setOnAction(e -> {
            currentStudent = "";
            showLogin();
        });

        VBox root = new VBox(18, heading, available, results, logout);
        root.setPadding(new Insets(25));

        showScene(root, 650, 400, "Student Dashboard");
    }

    // ---------------- AVAILABLE EXAMS ----------------

    private void showAvailableExams() {
        ListView<Exam> list = new ListView<>();
        ObservableList<Exam> available = FXCollections.observableArrayList();

        for (Exam exam : examList) {
            if (exam.active && !alreadyAttempted(exam.id)) {
                available.add(exam);
            }
        }

        list.setItems(available);

        Button start = new Button("Start Examination");
        Button back = new Button("Back");

        start.setOnAction(e -> {
            Exam selected = list.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showAlert("Selection Required", "Select an examination.");
                return;
            }

            List<Question> selectedQuestions = new ArrayList<>();
            for (Question q : questionList) {
                if (q.subject.equalsIgnoreCase(selected.subject)) {
                    selectedQuestions.add(q);
                }
            }

            if (selectedQuestions.isEmpty()) {
                showAlert("No Questions", "No questions are available.");
                return;
            }

            showQuiz(selected, selectedQuestions);
        });

        back.setOnAction(e -> showStudentDashboard());

        VBox root = new VBox(12,
                new Label("AVAILABLE EXAMINATIONS"),
                list, start, back);
        root.setPadding(new Insets(20));

        showScene(root, 700, 500, "Available Examinations");
    }

    // ---------------- QUIZ MODULE ----------------

    private void showQuiz(Exam exam, List<Question> questions) {
        Map<Question, String> answers = new LinkedHashMap<>();

        Label examHeading = new Label(exam.title + " - " + exam.subject);
        Label progress = new Label();
        Label questionText = new Label();

        ToggleGroup group = new ToggleGroup();

        RadioButton optionA = new RadioButton();
        RadioButton optionB = new RadioButton();
        RadioButton optionC = new RadioButton();
        RadioButton optionD = new RadioButton();

        optionA.setToggleGroup(group);
        optionB.setToggleGroup(group);
        optionC.setToggleGroup(group);
        optionD.setToggleGroup(group);

        Button next = new Button("Next");
        Button previous = new Button("Previous");
        Button submit = new Button("Submit Examination");

        final int[] index = {0};

        Runnable displayQuestion = () -> {
            Question q = questions.get(index[0]);

            progress.setText("Question " + (index[0] + 1) +
                    " of " + questions.size());
            questionText.setText(q.question);

            optionA.setText("A. " + q.a);
            optionB.setText("B. " + q.b);
            optionC.setText("C. " + q.c);
            optionD.setText("D. " + q.d);

            group.selectToggle(null);

            String saved = answers.get(q);
            if (saved != null) {
                switch (saved) {
                    case "A" -> group.selectToggle(optionA);
                    case "B" -> group.selectToggle(optionB);
                    case "C" -> group.selectToggle(optionC);
                    case "D" -> group.selectToggle(optionD);
                }
            }

            previous.setDisable(index[0] == 0);
            next.setDisable(index[0] == questions.size() - 1);
        };

        Runnable saveAnswer = () -> {
            Question q = questions.get(index[0]);
            Toggle selected = group.getSelectedToggle();

            if (selected == optionA) answers.put(q, "A");
            else if (selected == optionB) answers.put(q, "B");
            else if (selected == optionC) answers.put(q, "C");
            else if (selected == optionD) answers.put(q, "D");
            else answers.remove(q);
        };

        next.setOnAction(e -> {
            saveAnswer.run();
            index[0]++;
            displayQuestion.run();
        });

        previous.setOnAction(e -> {
            saveAnswer.run();
            index[0]--;
            displayQuestion.run();
        });

        submit.setOnAction(e -> {
            saveAnswer.run();

            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    "Are you sure you want to submit your examination?",
                    ButtonType.YES, ButtonType.NO);

            confirm.showAndWait().ifPresent(response -> {
                if (response == ButtonType.YES) {
                    int score = 0;
                    for (Question q : questions) {
                        if (q.answer.equals(answers.get(q))) score++;
                    }

                    Result result = new Result(
                            currentStudent, exam.id, score,
                            questions.size(), LocalDate.now().toString());

                    resultList.add(result);
                    appendFile(RESULTS, result.toCSV());

                    showAlert("Examination Submitted",
                            "Your score is " + score + " out of " +
                                    questions.size());

                    showStudentDashboard();
                }
            });
        });

        displayQuestion.run();

        VBox root = new VBox(15, examHeading, progress,
                questionText, optionA, optionB, optionC, optionD,
                new HBox(10, previous, next), submit);
        root.setPadding(new Insets(25));

        showScene(root, 750, 550, "Quiz");
    }

    // ---------------- RESULT MANAGEMENT ----------------

    // Reload the latest saved results whenever a result page is opened.
    private void reloadResults() {
        resultList.clear();

        for (String line : readFile(RESULTS)) {
            if (line == null || line.isBlank()) {
                continue;
            }

            try {
                Result result = Result.fromCSV(line);
                resultList.add(result);
            } catch (RuntimeException ex) {
                System.err.println("Skipping invalid result record: " + ex.getMessage());
            }
        }
    }

    private void showStudentResults() {
        // Read the CSV again so results saved during this or an earlier
        // application session are available.
        reloadResults();

        TableView<Result> table = new TableView<>();
        ObservableList<Result> mine = FXCollections.observableArrayList();

        for (Result result : resultList) {
            if (result.student != null &&
                    result.student.equalsIgnoreCase(currentStudent)) {
                mine.add(result);
            }
        }

        table.setItems(mine);
        table.setPlaceholder(new Label(
                "No examination results found for this student yet."));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<Result, String> examCol = new TableColumn<>("Exam ID");
        examCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyStringWrapper(
                        cell.getValue().exam));

        TableColumn<Result, Number> scoreCol = new TableColumn<>("Score");
        scoreCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyIntegerWrapper(
                        cell.getValue().score));

        TableColumn<Result, Number> totalCol = new TableColumn<>("Total");
        totalCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyIntegerWrapper(
                        cell.getValue().total));

        TableColumn<Result, String> dateCol = new TableColumn<>("Date");
        dateCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyStringWrapper(
                        cell.getValue().date));

        table.getColumns().setAll(examCol, scoreCol, totalCol, dateCol);

        Label count = new Label("Results found: " + mine.size());

        Button refresh = new Button("Refresh Results");
        refresh.setOnAction(e -> showStudentResults());

        Button back = new Button("Back");
        back.setOnAction(e -> showStudentDashboard());

        VBox root = new VBox(12,
                new Label("MY EXAMINATION RESULTS"),
                count, table, refresh, back);
        root.setPadding(new Insets(20));
        VBox.setVgrow(table, Priority.ALWAYS);

        showScene(root, 750, 500, "My Results");
    }

    private void showAdminResults() {
        // Reload from disk so the admin sees the latest saved submissions.
        reloadResults();

        TableView<Result> table = new TableView<>();
        table.setItems(resultList);
        table.setPlaceholder(new Label(
                "No student examination results have been saved yet."));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<Result, String> studentCol = new TableColumn<>("Student");
        studentCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyStringWrapper(
                        cell.getValue().student));

        TableColumn<Result, String> examCol = new TableColumn<>("Exam ID");
        examCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyStringWrapper(
                        cell.getValue().exam));

        TableColumn<Result, Number> scoreCol = new TableColumn<>("Score");
        scoreCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyIntegerWrapper(
                        cell.getValue().score));

        TableColumn<Result, Number> totalCol = new TableColumn<>("Total");
        totalCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyIntegerWrapper(
                        cell.getValue().total));

        TableColumn<Result, String> dateCol = new TableColumn<>("Date");
        dateCol.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyStringWrapper(
                        cell.getValue().date));

        table.getColumns().setAll(
                studentCol, examCol, scoreCol, totalCol, dateCol);

        Label count = new Label("Total result records: " + resultList.size());

        Button refresh = new Button("Refresh Results");
        refresh.setOnAction(e -> showAdminResults());

        Button back = new Button("Back");
        back.setOnAction(e -> showAdminDashboard());

        VBox root = new VBox(12,
                new Label("ALL STUDENT RESULTS"),
                count, table, refresh, back);
        root.setPadding(new Insets(20));
        VBox.setVgrow(table, Priority.ALWAYS);

        showScene(root, 850, 550, "All Results");
    }

    // ---------------- SCENE MANAGEMENT ----------------

    private void showScene(VBox root, int width, int height, String title) {
        Scene scene = new Scene(root, width, height);
        stage.setTitle(title);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
