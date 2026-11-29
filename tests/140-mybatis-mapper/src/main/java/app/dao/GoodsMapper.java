package app.dao;
import app.Goods;
import app.GoodsExample;
import java.util.List;
public interface GoodsMapper {
    Goods findOne(long id);
    List<Goods> findAll();
    int count();
    // MyBatis Generator's selective query: the XML reads example.oredCriteria[i].valid
    // and each selective column's escapedColumnName.
    List<Goods> selectByExampleSelective(GoodsExample example, Goods.Column... selective);
}
