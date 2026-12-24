// The report is one HTML file, so it can be opened with a double click.
export default {
  name: "Selassie's Table API tests",
  plugins: {
    awesome: {
      options: {
        reportName: "Selassie's Table API tests",
        singleFile: true,
        groupBy: ["feature", "suite"],
      },
    },
  },
};
