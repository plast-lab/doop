package app.dao.sub;
import app.Category;
import java.util.List;
public interface CategoryMapper { List<Category> byParent(Category parent); }
