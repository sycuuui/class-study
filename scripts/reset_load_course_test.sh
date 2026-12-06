#!/bin/bash
  docker exec course-mysql mysql -uroot -p1234 course -e "
  DELETE FROM enrollment;
  UPDATE course SET capacity = 100 WHERE id = 1;
  UPDATE course SET enrolled = 0 WHERE id = 1;
  "
  docker exec course-redis redis-cli SET course:1:remain 100