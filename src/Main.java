import java.sql.*;
import java.util.Scanner;

/* =========================
      ABSTRACTION
   ========================= */
interface RentalOperations {
    void rentCar(String phone, String model, int days);
    void returnCar(String phone, String model);
}

/* =========================
      MODEL - CUSTOMER
   ========================= */
class Customer {
    private String name;
    private int age;
    private String phone;

    public Customer(String name, int age, String phone) {
        this.name = name;
        this.age = age;
        this.phone = phone;
    }

    public String getName() { return name; }
    public int getAge() { return age; }
    public String getPhone() { return phone; }
}

/* =========================
      BASE MODEL (JDBC)
   ========================= */
class CarRentalSystem {
    protected Connection con;

    public CarRentalSystem() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            con = DriverManager.getConnection(
                    "jdbc:mysql://localhost:3306/carrentaldb",
                    "root",
                    ""
            );
            System.out.println("Connected to database");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void registerCustomer(Customer c) {
        try {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO customers VALUES (?, ?, ?)"
            );
            ps.setString(1, c.getName());
            ps.setInt(2, c.getAge());
            ps.setString(3, c.getPhone());
            ps.executeUpdate();
            System.out.println("Customer registered successfully!");
        } catch (Exception e) {
            System.out.println("Customer already exists!");
        }
    }

    public void showAvailableCars() {
        try {
            ResultSet rs = con.createStatement().executeQuery(
                    "SELECT model, rate_per_day FROM cars WHERE available = TRUE"
            );
            System.out.println("\nAvailable Cars:");
            while (rs.next()) {
                System.out.println(rs.getString(1) + " - ₹" + rs.getDouble(2));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

/* =========================
      MODEL WITH RETURNS
   ========================= */
class RentalModel extends CarRentalSystem implements RentalOperations {

    public void rentCar(String phone, String model, int days) {
        try {
            PreparedStatement ps = con.prepareStatement(
                    "SELECT rate_per_day FROM cars WHERE model=? AND available=TRUE"
            );
            ps.setString(1, model);
            ResultSet rs = ps.executeQuery();

            if (!rs.next()) {
                System.out.println("Car not available!");
                return;
            }

            double amount = rs.getDouble(1) * days;

            PreparedStatement rent = con.prepareStatement(
                    "INSERT INTO rentals(customer_phone, car_model, rent_days, amount, return_status) VALUES(?,?,?,?,FALSE)",
                    Statement.RETURN_GENERATED_KEYS
            );
            rent.setString(1, phone);
            rent.setString(2, model);
            rent.setInt(3, days);
            rent.setDouble(4, amount);
            rent.executeUpdate();

            con.createStatement().executeUpdate(
                    "UPDATE cars SET available=FALSE WHERE model='" + model + "'"
            );

            System.out.println("Car rented successfully!");
            System.out.println("Total Amount: ₹" + amount);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void returnCar(String phone, String model) {
        try {
            PreparedStatement ps = con.prepareStatement(
                    "SELECT rental_id FROM rentals WHERE customer_phone=? AND car_model=? AND return_status=FALSE"
            );
            ps.setString(1, phone);
            ps.setString(2, model);
            ResultSet rs = ps.executeQuery();

            if (!rs.next()) {
                System.out.println("No active rental found!");
                return;
            }

            int rentalId = rs.getInt(1);

            // update rentals
            con.createStatement().executeUpdate(
                    "UPDATE rentals SET return_status=TRUE WHERE rental_id=" + rentalId
            );

            // insert into returns table
            PreparedStatement ret = con.prepareStatement(
                    "INSERT INTO returns(rental_id, return_date) VALUES (?, CURDATE())"
            );
            ret.setInt(1, rentalId);
            ret.executeUpdate();

            // make car available again
            con.createStatement().executeUpdate(
                    "UPDATE cars SET available=TRUE WHERE model='" + model + "'"
            );

            System.out.println("Car returned successfully!");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

/* =========================
          VIEW
   ========================= */
class RentalView {
    Scanner sc = new Scanner(System.in);

    public String getName() {
        System.out.print("Enter name: ");
        return sc.nextLine();
    }

    public int getAge() {
        System.out.print("Enter age: ");
        return sc.nextInt();
    }

    public String getPhone() {
        sc.nextLine();
        System.out.print("Enter phone: ");
        return sc.nextLine();
    }

    public int menu() {
        System.out.println("\n1. Show Cars\n2. Rent Car\n3. Return Car\n4. Exit");
        return sc.nextInt();
    }

    public String getModel() {
        sc.nextLine();
        System.out.print("Enter car model: ");
        return sc.nextLine();
    }

    public int getDays() {
        System.out.print("Enter days: ");
        return sc.nextInt();
    }
}

/* =========================
        CONTROLLER
   ========================= */
class RentalController {
    private RentalModel model;
    private RentalView view;

    public RentalController(RentalModel m, RentalView v) {
        model = m;
        view = v;
    }

    public void start() {
        Customer c = new Customer(
                view.getName(),
                view.getAge(),
                view.getPhone()
        );

        model.registerCustomer(c);

        while (true) {
            switch (view.menu()) {
                case 1 -> model.showAvailableCars();
                case 2 -> model.rentCar(c.getPhone(), view.getModel(), view.getDays());
                case 3 -> model.returnCar(c.getPhone(), view.getModel());
                case 4 -> {
                    System.out.println("Thank you!");
                    return;
                }
                default -> System.out.println("Invalid choice");
            }
        }
    }
}

/* =========================
            MAIN
   ========================= */
public class Main {
    public static void main(String[] args) {
        new RentalController(new RentalModel(), new RentalView()).start();
    }
}
