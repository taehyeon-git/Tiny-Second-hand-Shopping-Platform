package com.tinysecondhand.marketplace.common.config;

import com.tinysecondhand.marketplace.category.entity.Category;
import com.tinysecondhand.marketplace.category.repository.CategoryRepository;
import com.tinysecondhand.marketplace.chat.entity.ChatMessage;
import com.tinysecondhand.marketplace.chat.entity.ChatRoom;
import com.tinysecondhand.marketplace.chat.entity.PublicChatMessage;
import com.tinysecondhand.marketplace.chat.repository.ChatMessageRepository;
import com.tinysecondhand.marketplace.chat.repository.ChatRoomRepository;
import com.tinysecondhand.marketplace.chat.repository.PublicChatChannelRepository;
import com.tinysecondhand.marketplace.chat.repository.PublicChatMessageRepository;
import com.tinysecondhand.marketplace.payment.entity.Payment;
import com.tinysecondhand.marketplace.payment.repository.PaymentRepository;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.ProductCondition;
import com.tinysecondhand.marketplace.product.entity.ProductImage;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.product.repository.ProductImageRepository;
import com.tinysecondhand.marketplace.product.repository.ProductRepository;
import com.tinysecondhand.marketplace.report.entity.Report;
import com.tinysecondhand.marketplace.report.repository.ReportRepository;
import com.tinysecondhand.marketplace.review.entity.Review;
import com.tinysecondhand.marketplace.review.repository.ReviewRepository;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.entity.TradeStatusHistory;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import com.tinysecondhand.marketplace.trade.policy.TradeStatusPolicy;
import com.tinysecondhand.marketplace.trade.repository.TradeStatusHistoryRepository;
import com.tinysecondhand.marketplace.trade.repository.TradeTransactionRepository;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.entity.UserProfile;
import com.tinysecondhand.marketplace.user.entity.UserRole;
import com.tinysecondhand.marketplace.user.repository.UserProfileRepository;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DevelopmentDataSeeder implements ApplicationRunner {
    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final CategoryRepository categories;
    private final ProductRepository products;
    private final ProductImageRepository images;
    private final ChatRoomRepository rooms;
    private final ChatMessageRepository messages;
    private final PublicChatChannelRepository publicChannels;
    private final PublicChatMessageRepository publicMessages;
    private final TradeTransactionRepository transactions;
    private final TradeStatusHistoryRepository histories;
    private final PaymentRepository payments;
    private final ReviewRepository reviews;
    private final ReportRepository reports;
    private final PasswordEncoder passwords;
    private final TradeStatusPolicy tradePolicy;
    private final JdbcTemplate jdbc;

    public DevelopmentDataSeeder(
            UserRepository users,
            UserProfileRepository profiles,
            CategoryRepository categories,
            ProductRepository products,
            ProductImageRepository images,
            ChatRoomRepository rooms,
            ChatMessageRepository messages,
            PublicChatChannelRepository publicChannels,
            PublicChatMessageRepository publicMessages,
            TradeTransactionRepository transactions,
            TradeStatusHistoryRepository histories,
            PaymentRepository payments,
            ReviewRepository reviews,
            ReportRepository reports,
            PasswordEncoder passwords,
            TradeStatusPolicy tradePolicy,
            JdbcTemplate jdbc) {
        this.users = users;
        this.profiles = profiles;
        this.categories = categories;
        this.products = products;
        this.images = images;
        this.rooms = rooms;
        this.messages = messages;
        this.publicChannels = publicChannels;
        this.publicMessages = publicMessages;
        this.transactions = transactions;
        this.histories = histories;
        this.payments = payments;
        this.reviews = reviews;
        this.reports = reports;
        this.passwords = passwords;
        this.tradePolicy = tradePolicy;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        User admin = createUser("admin@example.com", "admin", "Admin1234!", "다시마켓 운영자", UserRole.ADMIN, "서울");
        User seller = createUser("seller@example.com", "seller", "Seller1234!", "연남동 정리왕", UserRole.USER, "서울 마포구");
        User buyer = createUser("buyer@example.com", "buyer", "Buyer1234!", "망원동 이웃", UserRole.USER, "서울 마포구");

        List<Category> allCategories = categories.findAllByEnabledTrueOrderBySortOrderAsc();
        Category digital = allCategories.stream().filter(item -> item.getSlug().equals("digital")).findFirst().orElseThrow();
        Category furniture = allCategories.stream().filter(item -> item.getSlug().equals("furniture")).findFirst().orElseThrow();
        Category hobby = allCategories.stream().filter(item -> item.getSlug().equals("hobby")).findFirst().orElseThrow();

        Product camera = product(seller, digital, "후지필름 미러리스 카메라", "주말 여행에서만 사용한 카메라입니다. 정품 배터리와 스트랩을 함께 드려요.",
                690_000, ProductCondition.GOOD, TradeMethod.BOTH);
        image(camera, "seed-camera", "https://images.unsplash.com/photo-1516035069371-29a1b244cc32?auto=format&fit=crop&w=1200&q=85");

        Product chair = product(seller, furniture, "원목 라운지 체어", "생활 기스가 조금 있지만 흔들림 없이 튼튼합니다. 연남동 직거래를 선호해요.",
                85_000, ProductCondition.GOOD, TradeMethod.DIRECT);
        image(chair, "seed-chair", "https://images.unsplash.com/photo-1598300053650-6e5a7e0b3406?auto=format&fit=crop&w=1200&q=85");

        Product console = product(seller, hobby, "휴대용 게임기 풀세트", "본체와 충전기, 파우치 포함입니다. 액정 보호필름을 붙여 사용했습니다.",
                245_000, ProductCondition.LIKE_NEW, TradeMethod.SHIPPING);
        image(console, "seed-console", "https://images.unsplash.com/photo-1606144042614-b2417e99c4e3?auto=format&fit=crop&w=1200&q=85");

        Product lamp = product(seller, furniture, "빈티지 테이블 램프", "따뜻한 색감의 테이블 조명입니다. 전구를 새것으로 교체했습니다.",
                42_000, ProductCondition.GOOD, TradeMethod.BOTH);
        image(lamp, "seed-lamp", "https://images.unsplash.com/photo-1507473885765-e6ed057f782c?auto=format&fit=crop&w=1200&q=85");

        Product sold = product(seller, digital, "기계식 키보드", "거래 완료된 시드 상품입니다.",
                79_000, ProductCondition.GOOD, TradeMethod.SHIPPING);
        image(sold, "seed-keyboard", "https://images.unsplash.com/photo-1587829741301-dc798b83add3?auto=format&fit=crop&w=1200&q=85");

        ChatRoom room = rooms.save(new ChatRoom(camera, buyer, seller));
        jdbc.update("insert into chat_room_members (chat_room_id, user_id) values (?, ?), (?, ?)",
                room.getId(), buyer.getId(), room.getId(), seller.getId());
        messages.save(new ChatMessage(room, buyer, "카메라 아직 판매 중인가요?", "TEXT"));
        messages.save(new ChatMessage(room, seller, "네, 구성품 모두 있고 오늘 저녁 직거래도 가능해요.", "TEXT"));
        room.touch();

        publicChannels.findAll().stream().findFirst().ifPresent(channel -> {
            jdbc.update("insert into public_chat_members (channel_id, user_id) values (?, ?), (?, ?) on conflict do nothing",
                    channel.getId(), buyer.getId(), channel.getId(), seller.getId());
            publicMessages.save(new PublicChatMessage(channel, seller, "오늘 연남동 플리마켓 다녀오신 분 계세요?"));
        });

        TradeTransaction completed = transactions.save(new TradeTransaction(
                sold, buyer, seller, TradeMethod.SHIPPING));
        histories.save(new TradeStatusHistory(completed, null, TradeStatus.REQUESTED, buyer, "구매 요청"));
        advance(completed, TradeStatus.ACCEPTED, seller);
        advance(completed, TradeStatus.PAYMENT_PENDING, seller);
        sold.changeSaleStatus(SaleStatus.RESERVED);
        advance(completed, TradeStatus.PAID, buyer);
        Payment paid = new Payment(completed, "MOCK", "seed-payment-key-0001", completed.getAgreedPrice());
        paid.markPaid("mock_seed_payment");
        payments.save(paid);
        advance(completed, TradeStatus.PREPARING_SHIPMENT, seller);
        advance(completed, TradeStatus.SHIPPED, seller);
        advance(completed, TradeStatus.DELIVERED, buyer);
        advance(completed, TradeStatus.PURCHASE_CONFIRMED, buyer);
        advance(completed, TradeStatus.COMPLETED, buyer);
        sold.changeSaleStatus(SaleStatus.SOLD);
        reviews.save(new Review(completed, buyer, seller, 5, "설명과 같은 상품이었고 포장도 꼼꼼했어요."));
        reviews.save(new Review(completed, seller, buyer, 5, "약속한 시간에 빠르게 확인해 주신 좋은 이웃입니다."));

        TradeTransaction pending = transactions.save(new TradeTransaction(
                chair, buyer, seller, TradeMethod.DIRECT));
        histories.save(new TradeStatusHistory(pending, null, TradeStatus.REQUESTED, buyer, "구매 요청"));

        reports.save(new Report(
                buyer, "PRODUCT", lamp.getId(), "FALSE_LISTING",
                "상품 설명의 구성품 정보를 다시 확인해 주세요.", 25));
    }

    private User createUser(
            String email, String loginId, String password, String nickname, UserRole role, String region) {
        User user = users.save(new User(email, loginId, passwords.encode(password), nickname, role));
        profiles.save(new UserProfile(user, region));
        return user;
    }

    private Product product(
            User seller,
            Category category,
            String title,
            String description,
            long price,
            ProductCondition condition,
            TradeMethod method) {
        return products.save(new Product(
                seller, category, title, description, price, condition,
                "서울 마포구", null, null, method, method == TradeMethod.SHIPPING));
    }

    private void image(Product product, String key, String url) {
        images.save(new ProductImage(
                product, key, key + ".jpg", "image/jpeg", 0, url, url, 0, true));
    }

    private void advance(TradeTransaction transaction, TradeStatus target, User actor) {
        TradeStatus from = transaction.transition(target, tradePolicy);
        histories.save(new TradeStatusHistory(transaction, from, target, actor, "개발 시드"));
    }
}
