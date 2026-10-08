package com.agrocast;

import com.agrocast.model.Parcel;
import com.agrocast.model.TradingHubCapacity;
import com.agrocast.repository.ParcelRepository;
import com.agrocast.repository.TradingHubCapacityRepository;
import com.agrocast.service.GddEngine;
import com.agrocast.service.WeatherService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;

import java.time.LocalDate;
import java.util.List;
import java.util.Random;

/**
 * AgroCast API entrypoint.
 *
 * Normal run:   mvn spring-boot:run           (or: java -jar target/agrocast.jar)
 * Seed + exit:  mvn spring-boot:run -Dspring-boot.run.arguments="--seed.run=true,--seed.reset=true"
 *               (add ,--seed.offline=true to skip the network and use synthetic weather)
 */
@SpringBootApplication
public class AgrocastApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext ctx = SpringApplication.run(AgrocastApplication.class, args);
        // If this was a --seed.run=true invocation, SeedDataRunner below already ran and we exit cleanly.
        if (Boolean.parseBoolean(ctx.getEnvironment().getProperty("seed.run", "false"))) {
            ctx.close();
        }
    }

    /**
     * Seeds a mock trading hub + 20 staggered Atok, Benguet cabbage parcels, mirroring the
     * capstone's original Python scripts/seed_data.py. Only runs when --seed.run=true is passed,
     * so a normal `mvn spring-boot:run` never touches the database on startup.
     */
    @Bean
    CommandLineRunner seedRunner(
            ParcelRepository parcelRepo,
            TradingHubCapacityRepository hubRepo,
            GddEngine gddEngine,
            WeatherService weatherService,
            @Value("${seed.run:false}") boolean shouldRun,
            @Value("${seed.reset:false}") boolean reset
    ) {
        return args -> {
            if (!shouldRun) {
                return;
            }
            if (reset) {
                parcelRepo.deleteAll();
                hubRepo.deleteAll();
            }
            if (parcelRepo.count() > 0) {
                System.out.println("Database already has parcels. Re-run with --seed.reset=true to reseed.");
                return;
            }

            TradingHubCapacity hub = new TradingHubCapacity();
            hub.setHubName("La Trinidad BAPTC");
            hub.setWeeklyAbsorptionLimitTons(300.0);
            hubRepo.save(hub);

            double centerLat = 16.58, centerLon = 120.70;
            String[] owners = {"Juan Dela Cruz", "Maria Bagwan", "Pedro Lacsamana", "Rosa Sagsagen",
                    "Andres Palaan", "Lorna Cayat", "Domingo Awingan", "Elena Pilando",
                    "Carlos Bayanes", "Tessie Molintas"};
            String[] barangays = {"Paoay", "Abiang", "Caliking", "Cattubo", "Naguey", "Pasdong"};
            // (days-before-today range, how many parcels) -- tuned so the 14-day forecast shows an
            // early-warning glut a few days out rather than one that has already landed.
            int[][] cohorts = {{94, 97, 12}, {84, 88, 5}, {55, 65, 3}};

            Random rng = new Random(42); // deterministic demo data
            LocalDate today = LocalDate.now();
            int n = 0;
            for (int[] cohort : cohorts) {
                int lo = cohort[0], hi = cohort[1], count = cohort[2];
                for (int i = 0; i < count; i++) {
                    n++;
                    Parcel p = new Parcel();
                    p.setName(String.format("Atok Plot %02d (%s)", n, barangays[rng.nextInt(barangays.length)]));
                    p.setOwner(owners[rng.nextInt(owners.length)]);
                    p.setCropType("cabbage");
                    p.setAreaHectares(round2(0.8 + rng.nextDouble() * (3.0 - 0.8)));
                    p.setPlantingDate(today.minusDays(lo + rng.nextInt(hi - lo + 1)));
                    p.setLatitude(round5(centerLat + (rng.nextDouble() - 0.5) * 0.04));
                    p.setLongitude(round5(centerLon + (rng.nextDouble() - 0.5) * 0.04));
                    gddEngine.refreshParcel(p, weatherService, today);
                    parcelRepo.save(p);
                }
            }

            List<Parcel> all = parcelRepo.findAll();
            System.out.printf("Seeded hub '%s' (%.0f t/week) and %d parcels [weather mode: %s]%n",
                    hub.getHubName(), hub.getWeeklyAbsorptionLimitTons(), n, weatherService.getMode());
            System.out.println("Open http://127.0.0.1:8080/ once the app is running normally to see the forecast.");
        };
    }

    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
    private static double round5(double v) { return Math.round(v * 100000.0) / 100000.0; }
}
