package com.gamesup.common;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import com.gamesup.author.Author;
import com.gamesup.category.Category;
import com.gamesup.purchase.Purchase;
import com.gamesup.purchase.PurchaseLine;
import com.gamesup.game.Edition;
import com.gamesup.game.Game;
import com.gamesup.game.PriceUnit;
import com.gamesup.note.Note;
import com.gamesup.publisher.Publisher;
import com.gamesup.stock.Stock;
import com.gamesup.user.Role;
import com.gamesup.user.User;

/**
 * Builds valid entities with fixed values for unit tests: nothing is saved, no Spring context.
 * The constants let the tests assert on the values these entities hold.
 */
public final class TestDataFactory {

    public static final LocalDateTime FIXED_DATE = LocalDateTime.of(2026, 1, 1, 12, 0);

    public static final String USER_ID = "user-1";
    public static final String USER_LAST_NAME = "Dupont";
    public static final String USER_FIRST_NAME = "Jean";
    public static final String USER_EMAIL = "jean.dupont@gamesup.com";
    public static final String USER_PASSWORD = "password123";
    public static final String USER_PHONE = "0600000000";

    /** Another signed-in user: used to check that a user cannot reach the data of USER_ID. */
    public static final String OTHER_USER_ID = "user-2";

    public static final String CATEGORY_ID = "category-1";
    public static final String CATEGORY_NAME = "Strategy";
    public static final String CATEGORY_DESCRIPTION = "Games where planning matters";

    public static final String GAME_ID = "game-1";
    public static final String GAME_NAME = "Catan";

    public static final String PUBLISHER_ID = "publisher-1";
    public static final String PUBLISHER_NAME = "Asmodee";
    public static final String PUBLISHER_SIRET_NUMBER = "12345678900012";

    public static final String EDITION_ID = "edition-1";
    public static final String EDITION_LANGUAGE = "French";
    public static final BigDecimal EDITION_PRICE = new BigDecimal("39.90");
    public static final String EDITION_EAN = "3558380077411";

    public static final String OTHER_EDITION_ID = "edition-2";
    public static final BigDecimal OTHER_EDITION_PRICE = new BigDecimal("15.00");
    public static final String OTHER_EDITION_EAN = "3760052140003";

    public static final String AUTHOR_ID = "author-1";
    public static final String AUTHOR_NAME = "Klaus Teuber";

    public static final String NOTE_ID = "note-1";
    public static final String NOTE_CONTENT = "Great game to play with friends";

    public static final String PURCHASE_ID = "purchase-1";
    public static final String LINE_ID = "line-1";
    public static final int LINE_QUANTITY = 2;

    private TestDataFactory() {
    }

    // ---------- user ----------

    public static User createUser() {
        return new User(USER_ID, USER_LAST_NAME, USER_FIRST_NAME, USER_EMAIL, USER_PASSWORD,
                Role.CLIENT, USER_PHONE, FIXED_DATE, FIXED_DATE);
    }

    /** Builds the Jwt that Spring gives to a controller for the given user, without any Spring context. */
    public static Jwt createJwt(String userId) {
        return Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject(userId)
                .build();
    }

    // ---------- category, game, publisher ----------

    public static Category createCategory() {
        return new Category(CATEGORY_ID, CATEGORY_NAME, CATEGORY_DESCRIPTION, FIXED_DATE, FIXED_DATE);
    }

    public static Game createGame() {
        return createGame(GAME_ID);
    }

    public static Game createGame(String gameId) {
        return new Game(gameId, GAME_NAME, createCategory(), FIXED_DATE, FIXED_DATE);
    }

    public static Publisher createPublisher() {
        return new Publisher(PUBLISHER_ID, PUBLISHER_NAME, PUBLISHER_SIRET_NUMBER, FIXED_DATE, FIXED_DATE);
    }

    // ---------- edition, stock ----------

    public static Edition createEdition() {
        return createEdition(EDITION_ID, EDITION_PRICE, EDITION_EAN);
    }

    /** A second edition of the same game, with its own id, price and EAN (EANs are unique). */
    public static Edition createOtherEdition() {
        return createEdition(OTHER_EDITION_ID, OTHER_EDITION_PRICE, OTHER_EDITION_EAN);
    }

    private static Edition createEdition(String editionId, BigDecimal price, String ean) {
        return new Edition(editionId, EDITION_LANGUAGE, price, PriceUnit.EUROS, ean,
                createGame(), createPublisher(), FIXED_DATE, FIXED_DATE);
    }

    /**
     * The stock's id is copied from its edition by @MapsId when Hibernate saves it:
     * without a database, it is set by reflection to match a stock loaded from the repository.
     */
    public static Stock createStock(Edition edition, int quantity) {
        Stock stock = new Stock(quantity, edition, FIXED_DATE, FIXED_DATE);
        ReflectionTestUtils.setField(stock, "id", edition.getId());
        return stock;
    }

    // ---------- author, note ----------

    public static Author createAuthor() {
        return new Author(AUTHOR_ID, AUTHOR_NAME, FIXED_DATE, FIXED_DATE);
    }

    public static Note createNote() {
        return new Note(NOTE_ID, NOTE_CONTENT, createUser(), createGame(), FIXED_DATE, FIXED_DATE);
    }

    // ---------- purchase ----------

    /** An unpaid purchase with one line of LINE_QUANTITY x EDITION_ID. */
    public static Purchase createUnpaidPurchase() {
        return createPurchase(false, false);
    }

    /** A paid, not yet delivered purchase with one line of LINE_QUANTITY x EDITION_ID. */
    public static Purchase createPaidPurchase() {
        return createPurchase(true, false);
    }

    /** A paid and delivered purchase with one line of LINE_QUANTITY x EDITION_ID. */
    public static Purchase createDeliveredPurchase() {
        return createPurchase(true, true);
    }

    /** A purchase always has at least one line: it is built with one. */
    private static Purchase createPurchase(boolean paid, boolean delivered) {
        Purchase purchase = new Purchase(PURCHASE_ID, paid, delivered, false, createUser(), FIXED_DATE, FIXED_DATE);
        PurchaseLine line = purchase.newLine(createEdition(), LINE_QUANTITY);
        // The line id is generated by Hibernate on save: set it so the line can be found by id
        ReflectionTestUtils.setField(line, "id", LINE_ID);
        return purchase;
    }
}
