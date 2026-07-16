INSERT INTO categories (name, slug, sort_order) VALUES
('디지털기기', 'digital', 10),
('생활가전', 'appliances', 20),
('가구·인테리어', 'furniture', 30),
('유아동', 'kids', 40),
('생활·주방', 'living', 50),
('여성의류', 'women-fashion', 60),
('남성패션', 'men-fashion', 70),
('스포츠·레저', 'sports', 80),
('취미·게임', 'hobby', 90),
('도서', 'books', 100),
('반려동물용품', 'pets', 110),
('기타', 'etc', 999);

INSERT INTO prohibited_keywords (keyword, severity) VALUES
('마약', 100),
('대포통장', 100),
('신분증 판매', 100),
('불법 의약품', 90),
('외부 메신저로 연락', 50);

INSERT INTO public_chat_channels (channel_type, reference_key, name) VALUES
('GLOBAL', 'global', '전체 동네 이야기'),
('REGION', 'seoul-mapogu', '서울 마포구'),
('CATEGORY', 'digital', '디지털기기 이야기');

INSERT INTO announcements (title, content, pinned, visible_from)
VALUES ('다시마켓에 오신 것을 환영합니다', '안전한 거래를 위해 앱 안에서 대화하고, 외부 송금 유도에 주의해 주세요.', TRUE, CURRENT_TIMESTAMP);
