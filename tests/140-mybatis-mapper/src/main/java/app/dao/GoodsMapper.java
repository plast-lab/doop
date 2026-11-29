package app.dao;
import app.Goods;
import app.GoodsExample;
import java.util.List;
import org.apache.ibatis.annotations.Param;
public interface GoodsMapper {
    Goods findOne(long id);
    List<Goods> findAll();
    int count();
    // MyBatis Generator's selective query and insert: GoodsMapper.xml reads the
    // example's criteria, each selective column's escapedColumnName, the record's
    // name, and sets the generated id.
    List<Goods> selectByExampleSelective(@Param("example") GoodsExample example, @Param("selective") Goods.Column... selective);
    int insertSelective(Goods record);
    // A single List parameter: the XML names it "list".
    int insertBatch(List<Goods> records);
}
