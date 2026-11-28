package app.dao;
import app.Goods;
import java.util.List;
public interface GoodsMapper {
    Goods findOne(long id);
    List<Goods> findAll();
    int count();
}
