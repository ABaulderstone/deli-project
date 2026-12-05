import { faPen, faTrash } from "@fortawesome/free-solid-svg-icons";
import Badge from "../../../../ui/components/Badge/Badge";
import IconButton from "../../../../ui/components/IconButton/IconButton";
import type { Category } from "../../types";

interface CategoryListProps {
  /** already sorted by the backend (sort order, then name) */
  categories: Category[];
  onEdit: (category: Category) => unknown;
  onDelete: (category: Category) => unknown;
}

export default function CategoryList({
  categories,
  onEdit,
  onDelete,
}: CategoryListProps) {
  return (
    <ul
      aria-label="Categories"
      className="border-line bg-surface divide-line divide-y rounded-xl border"
    >
      {categories.map((category) => (
        <li
          key={category.id}
          className="flex flex-wrap items-center gap-x-4 gap-y-2 px-4 py-3"
        >
          <div className="min-w-0 flex-1">
            <p className="text-heading truncate font-medium">{category.name}</p>
            <p className="truncate font-mono text-xs">/{category.slug}</p>
          </div>
          <span className="text-xs">Order {category.sortOrder}</span>
          <Badge variant={category.active ? "success" : "neutral"}>
            {category.active ? "Active" : "Inactive"}
          </Badge>
          <div className="flex gap-1">
            <IconButton
              icon={faPen}
              label={`Edit ${category.name}`}
              onClick={() => onEdit(category)}
            />
            <IconButton
              icon={faTrash}
              label={`Delete ${category.name}`}
              variant="danger"
              onClick={() => onDelete(category)}
            />
          </div>
        </li>
      ))}
    </ul>
  );
}
