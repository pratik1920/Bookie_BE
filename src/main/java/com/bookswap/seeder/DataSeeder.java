package com.bookswap.seeder;

import com.bookswap.entity.BookListing;
import com.bookswap.entity.User;
import com.bookswap.enums.BookCondition;
import com.bookswap.enums.BookType;
import com.bookswap.enums.ListingStatus;
import com.bookswap.repository.BookListingRepository;
import com.bookswap.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Component
@Profile("dev")
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final BookListingRepository bookListingRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Database already seeded — skipping.");
            return;
        }

        log.info("Seeding database with sample data...");

        String encodedPassword = passwordEncoder.encode("password123");

        User ava = userRepository.save(User.builder()
            .name("Ava Thompson")
            .email("ava.thompson@berkeley.edu")
            .emailVerified(true)
            .emailVerifiedAt(LocalDateTime.now())
            .password(encodedPassword)
            .university("UC Berkeley")
            .initials("AT")
            .rating(4.9)
            .totalSales(32)
            .responseTime("Under 1 hour")
            .responseRate("98%")
            .memberSince("2023")
            .build());

        User jordan = userRepository.save(User.builder()
            .name("Jordan Patel")
            .email("jordan.patel@mit.edu")
            .emailVerified(true)
            .emailVerifiedAt(LocalDateTime.now())
            .password(encodedPassword)
            .university("MIT")
            .initials("JP")
            .rating(4.8)
            .totalSales(21)
            .responseTime("Under 2 hours")
            .responseRate("95%")
            .memberSince("2022")
            .build());

        User miguel = userRepository.save(User.builder()
            .name("Miguel Rivera")
            .email("miguel.rivera@ucla.edu")
            .emailVerified(true)
            .emailVerifiedAt(LocalDateTime.now())
            .password(encodedPassword)
            .university("UCLA")
            .initials("MR")
            .rating(4.7)
            .totalSales(18)
            .responseTime("Within 4 hours")
            .responseRate("92%")
            .memberSince("2024")
            .build());

        User emily = userRepository.save(User.builder()
            .name("Emily Chen")
            .email("emily.chen@stanford.edu")
            .emailVerified(true)
            .emailVerifiedAt(LocalDateTime.now())
            .password(encodedPassword)
            .university("Stanford University")
            .initials("EC")
            .rating(5.0)
            .totalSales(40)
            .responseTime("Under 1 hour")
            .responseRate("99%")
            .memberSince("2021")
            .build());

        // Listing 1
        bookListingRepository.save(BookListing.builder()
            .title("Calculus: Early Transcendentals")
            .author("James Stewart")
            .subject("Mathematics")
            .type(BookType.TEXTBOOK)
            .condition(BookCondition.FAIR)
            .description("Great textbook covering single and multi-variable calculus. Some highlighting but fully usable.")
            .price(new BigDecimal("60.00"))
            .originalPrice(new BigDecimal("180.00"))
            .edition("8th Edition")
            .isbn("978-1285741550")
            .pickupLocation("UC Berkeley - Sproul Hall Lobby")
            .postedDate(LocalDate.of(2026, 6, 10))
            .status(ListingStatus.ACTIVE)
            .seller(ava)
            .build());

        // Listing 2
        bookListingRepository.save(BookListing.builder()
            .title("Psychology Study Guide - Midterm & Final")
            .author("Study Materials")
            .subject("Study Notes")
            .type(BookType.STUDY_GUIDE)
            .condition(BookCondition.LIKE_NEW)
            .description("Comprehensive study guide covering all major topics for Intro to Psychology. Perfect for midterm and final prep.")
            .price(new BigDecimal("15.00"))
            .originalPrice(new BigDecimal("45.00"))
            .pickupLocation("MIT - Student Center Room 105")
            .postedDate(LocalDate.of(2026, 6, 11))
            .status(ListingStatus.ACTIVE)
            .seller(jordan)
            .build());

        // Listing 3
        bookListingRepository.save(BookListing.builder()
            .title("Introduction to Algorithms")
            .author("Cormen, Leiserson, Rivest, Stein")
            .subject("Computer Science")
            .type(BookType.TEXTBOOK)
            .condition(BookCondition.GOOD)
            .description("The definitive algorithms textbook. Covers sorting, data structures, graph algorithms, and more. Minor wear on cover.")
            .price(new BigDecimal("72.00"))
            .originalPrice(new BigDecimal("120.00"))
            .edition("4th Edition")
            .isbn("978-0262046305")
            .pickupLocation("Stanford University - Green Library Entrance")
            .postedDate(LocalDate.of(2026, 6, 9))
            .status(ListingStatus.ACTIVE)
            .seller(emily)
            .build());

        // Listing 4
        bookListingRepository.save(BookListing.builder()
            .title("General Physics Formula Notes")
            .author("Ava Thompson")
            .subject("Physics")
            .type(BookType.NOTES)
            .condition(BookCondition.LIKE_NEW)
            .description("Handwritten and typed formula sheets covering mechanics, electromagnetism, and thermodynamics. Never used in exam.")
            .price(new BigDecimal("18.00"))
            .originalPrice(new BigDecimal("55.00"))
            .pickupLocation("UC Berkeley - Sproul Hall Lobby")
            .postedDate(LocalDate.of(2026, 6, 12))
            .status(ListingStatus.ACTIVE)
            .seller(ava)
            .build());

        // Listing 5
        bookListingRepository.save(BookListing.builder()
            .title("Campbell Biology")
            .author("Urry et al.")
            .subject("Biology")
            .type(BookType.TEXTBOOK)
            .condition(BookCondition.GOOD)
            .description("Essential biology textbook used in intro and advanced biology courses. Good condition with minimal annotations.")
            .price(new BigDecimal("68.00"))
            .originalPrice(new BigDecimal("165.00"))
            .edition("12th Edition")
            .isbn("978-0135188743")
            .pickupLocation("UCLA - Powell Library Entrance")
            .postedDate(LocalDate.of(2026, 6, 8))
            .status(ListingStatus.ACTIVE)
            .seller(miguel)
            .build());

        // Listing 6
        bookListingRepository.save(BookListing.builder()
            .title("Principles of Microeconomics")
            .author("N. Gregory Mankiw")
            .subject("Business")
            .type(BookType.TEXTBOOK)
            .condition(BookCondition.ACCEPTABLE)
            .description("Classic economics textbook. Covers supply/demand, market structures, and policy analysis. Some wear and highlighting.")
            .price(new BigDecimal("25.00"))
            .originalPrice(new BigDecimal("95.00"))
            .edition("9th Edition")
            .isbn("978-0357133484")
            .pickupLocation("MIT - Student Center Room 105")
            .postedDate(LocalDate.of(2026, 6, 7))
            .status(ListingStatus.ACTIVE)
            .seller(jordan)
            .build());

        // Listing 7
        bookListingRepository.save(BookListing.builder()
            .title("Discrete Math Quick Notes")
            .author("Emily Chen")
            .subject("Mathematics")
            .type(BookType.NOTES)
            .condition(BookCondition.LIKE_NEW)
            .description("Concise notes on sets, logic, proofs, graph theory, and combinatorics. Organized by topic for quick review.")
            .price(new BigDecimal("20.00"))
            .originalPrice(new BigDecimal("50.00"))
            .pickupLocation("Stanford University - Green Library Entrance")
            .postedDate(LocalDate.of(2026, 6, 12))
            .status(ListingStatus.ACTIVE)
            .seller(emily)
            .build());

        // Listing 8
        bookListingRepository.save(BookListing.builder()
            .title("Organic Chemistry I Study Guide")
            .author("Jordan Patel")
            .subject("Study Notes")
            .type(BookType.STUDY_GUIDE)
            .condition(BookCondition.GOOD)
            .description("Detailed study guide for Orgo I covering nomenclature, stereochemistry, reactions, and mechanisms. Very helpful for exams.")
            .price(new BigDecimal("22.00"))
            .originalPrice(new BigDecimal("70.00"))
            .pickupLocation("MIT - Student Center Room 105")
            .postedDate(LocalDate.of(2026, 6, 6))
            .status(ListingStatus.ACTIVE)
            .seller(jordan)
            .build());

        log.info("Seeding complete: 4 users and 8 book listings created.");
    }
}
