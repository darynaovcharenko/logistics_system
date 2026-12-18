package ua.kpi.logistics.service;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import ua.kpi.logistics.entity.*;
import ua.kpi.logistics.repo.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final String PASSWORD = "88888888";
    private static final int DAYS = 60;

    private final UserRepo users;
    private final UnitRepo units;
    private final CategoryRepo categories;
    private final ItemRepo items;
    private final StockRepo stocks;
    private final ConsumptionRepo consumptions;
    private final IntensityRepo intensities;
    private final DepotRepo depots;
    private final RiskZoneRepo zones;
    private final PasswordEncoder encoder;

    public DataSeeder(UserRepo users, UnitRepo units, CategoryRepo categories, ItemRepo items, StockRepo stocks,
                      ConsumptionRepo consumptions, IntensityRepo intensities, DepotRepo depots,
                      RiskZoneRepo zones, PasswordEncoder encoder) {
        this.users = users;
        this.units = units;
        this.categories = categories;
        this.items = items;
        this.stocks = stocks;
        this.consumptions = consumptions;
        this.intensities = intensities;
        this.depots = depots;
        this.zones = zones;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (users.count() > 0) return;
        Random rnd = new Random(42);        

        // довідники
        Category med = category("Медичне забезпечення", 3);
        Category fuel = category("Паливо", 3);
        Category comm = category("Зв'язок", 2);
        Category food = category("Продукти харчування", 2);

        Object[][] itemDefs = {
                {"Турнікет", "шт", med, "турнікети,турнікет cat", 0.02},
                {"Бинт", "шт", med, "бинти", 0.15},
                {"Паливо дизельне", "л", fuel, "дизпаливо,дизель,дп", 1.2},
                {"Акумулятор для рацій", "шт", comm, "акумулятори,акб", 0.03},
                {"Вода питна", "л", food, "вода", 3.0},
        };
        List<Item> itemList = new ArrayList<>();
        Map<Long, Double> perPerson = new HashMap<>();
        for (Object[] d : itemDefs) {
            Item it = new Item();
            it.setName((String) d[0]);
            it.setUnitOfMeasure((String) d[1]);
            it.setCategory((Category) d[2]);
            it.setAliases((String) d[3]);
            it = items.save(it);
            itemList.add(it);
            perPerson.put(it.getId(), (Double) d[4]);
        }

        // підрозділи
        Object[][] unitDefs = {
                {"Частина №3", "B", 49.55, 30.35, 55}, {"Частина №5", "A", 50.05, 30.90, 80},
                {"Частина №7", "B", 49.80, 31.60, 40}, {"Частина №12", "B", 49.35, 31.05, 95},
                {"Частина №16", "A", 50.30, 31.75, 60}, {"Частина №21", "C", 49.95, 32.30, 110},
                {"Частина №34", "C", 49.60, 32.10, 70}, {"Частина №45", "A", 50.15, 30.40, 65},
        };
        List<MilitaryUnit> unitList = new ArrayList<>();
        for (Object[] d : unitDefs) {
            MilitaryUnit u = new MilitaryUnit();
            u.setName((String) d[0]);
            u.setDirection((String) d[1]);
            u.setLat((Double) d[2]);
            u.setLon((Double) d[3]);
            u.setPersonnel((Integer) d[4]);
            unitList.add(units.save(u));
        }

        // склади та зона ризику
        depot("Склад «Північ»", 50.45, 31.10, 2, 2500);
        depot("Склад «Південь»", 49.25, 31.50, 2, 2500);
        RiskZone z = new RiskZone();
        z.setName("Зона підвищеного ризику №1");
        z.setLat(49.95);
        z.setLon(31.55);
        z.setRadiusKm(20);
        z.setWeight(0.8);
        zones.save(z);

        user("admin@logistics.local", "Адміністратор системи", Role.ADMIN, null);
        user("planner@logistics.local", "Планувальник штабу", Role.PLANNER, null);
        user("operator@logistics.local", "Оператор даних", Role.OPERATOR, null);
        user("logist@logistics.local", "Логіст", Role.LOGIST, null);
        user("analyst@logistics.local", "Аналітик", Role.ANALYST, null);
        for (MilitaryUnit u : unitList) {
            String num = u.getName().replaceAll("\\D", "");
            user("unit" + num + "@logistics.local", "Користувач (" + u.getName() + ")", Role.USER, u);
        }

        // показник інтенсивності за напрямками
        LocalDate today = LocalDate.now();
        Map<String, double[]> intensity = new HashMap<>();
        String[] dirs = {"A", "B", "C"};
        double[] phase = {0.0, 2.0, 4.0};
        List<IntensityIndex> idxRows = new ArrayList<>();
        for (int k = 0; k < dirs.length; k++) {
            double[] values = new double[DAYS];
            for (int i = 0; i < DAYS; i++) {
                double v = 0.5 + 0.3 * Math.sin(2 * Math.PI * i / 25.0 + phase[k]) + rnd.nextGaussian() * 0.04;
                values[i] = Math.min(1.0, Math.max(0.0, v));
                IntensityIndex row = new IntensityIndex();
                row.setDirection(dirs[k]);
                row.setDay(today.minusDays(DAYS - i));    
                row.setIdxValue(Math.round(values[i] * 1000) / 1000.0);
                idxRows.add(row);
            }
            intensity.put(dirs[k], values);
        }
        intensities.saveAll(idxRows);

        // історія споживання та поточні запаси
        List<Consumption> consRows = new ArrayList<>();
        for (MilitaryUnit u : unitList) {
            double[] inten = intensity.get(u.getDirection());
            for (Item it : itemList) {
                double base = u.getPersonnel() * perPerson.get(it.getId());
                for (int i = 1; i < DAYS; i++) {
                    LocalDate day = today.minusDays(DAYS - i);
                    // інтенсивність, день тижня, випадковість
                    double weekday = (day.getDayOfWeek().getValue() >= 6) ? 0.9 : 1.05;
                    double mean = base * (0.7 + 0.8 * inten[i - 1]) * weekday;
                    double qty = Math.max(0, Math.round(mean + rnd.nextGaussian() * Math.sqrt(mean) * 0.6));
                    Consumption c = new Consumption();
                    c.setUnit(u);
                    c.setItem(it);
                    c.setDay(day);
                    c.setQuantity(qty);
                    consRows.add(c);
                }
                
                Stock s = new Stock();
                s.setUnit(u);
                s.setItem(it);
                s.setQuantity(Math.round(base * (1.5 + rnd.nextDouble() * 10.5)));
                s.setUpdatedAt(LocalDateTime.now());
                stocks.save(s);
            }
        }
        consumptions.saveAll(consRows);
        System.out.println(">>> Готово. Користувачі: admin@logistics.local, planner@..., operator@..., logist@..., "
                + "analyst@..., unit16@... Пароль: " + PASSWORD);
    }

    private Category category(String name, int criticality) {
        Category c = new Category();
        c.setName(name);
        c.setCriticality(criticality);
        return categories.save(c);
    }

    private void depot(String name, double lat, double lon, int vehicles, int capacity) {
        Depot d = new Depot();
        d.setName(name);
        d.setLat(lat);
        d.setLon(lon);
        d.setVehicles(vehicles);
        d.setCapacity(capacity);
        depots.save(d);
    }

    private void user(String email, String name, Role role, MilitaryUnit unit) {
        AppUser u = new AppUser();
        u.setEmail(email);
        u.setFullName(name);
        u.setRole(role);
        u.setUnit(unit);
        u.setPasswordHash(encoder.encode(PASSWORD));
        users.save(u);
    }
}
